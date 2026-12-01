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

package com.wanbaohe.blessingwall.screen

import android.provider.Settings
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 祈福详情页全屏前景沉浸层（挂在 `BaseScreen.foreground`，纯绘制不拦截触摸）。
 *
 * 包含两层零分配单 Canvas 动效：
 * 1. **全屏祈愿流光幕**：
 *    - 东方主题（木鱼/财神/观音/烧香/招财猫）：半透明古风竖排流光签自下而上缓升，避让中心形象面部，
 *      点击祈福时整体光幕提亮并浮现居中诗意呼吸金句；
 *    - 现代/西方主题（丘比特/天使/四叶草/捕梦网等）：星尘漂浮微光字幕 + 中上方呼吸聚焦金句；
 *    - 优先流转用户写下的心愿，未写时自动回落到主题标题/副标题/祝福语；
 *    - 自动响应系统「减弱动画」设置（`ANIMATOR_DURATION_SCALE == 0` 时仅保留柔和静态金句）。
 * 2. **点击粒子爆发**：替代原全局 `FullscreenPopup`，页面退出即自动销毁，彻底避免特效残留。
 */
@Composable
internal fun BlessingImmersiveForeground(
    type: BlessingType,
    isEasternStyle: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    primaryPhrase: String,
    secondaryPhrase: String,
    tapHighlightText: String,
    tapTrigger: Int,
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
    val phrasePool = remember(primaryPhrase, secondaryPhrase, tapHighlightText) {
        buildPhrasePool(primaryPhrase, secondaryPhrase, tapHighlightText)
    }

    val streamStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = if (isEasternStyle) 2.sp else 0.6.sp,
    )
    val highlightStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        letterSpacing = if (isEasternStyle) 3.sp else 0.8.sp,
    )

    // 预测量流光字幕与点击聚焦金句，绘制期每帧零文本布局分配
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
    val measuredHighlight = remember(tapHighlightText, highlightStyle) {
        if (tapHighlightText.isBlank()) null
        else textMeasurer.measure(text = tapHighlightText, style = highlightStyle, maxLines = 2)
    }

    // 固定对象池：18 条全屏景深字幕轨（左右避让中心形象） + 28 个点击粒子
    val streamSlots = remember(isEasternStyle) {
        buildStreamSlots(count = 18, isEasternStyle = isEasternStyle)
    }
    val burstParticles = remember(type) {
        buildBurstParticles(count = 28)
    }
    val heartPath = remember { buildUnitHeartPath() }

    val transition = rememberInfiniteTransition(label = "blessingPrayerCurtain")
    val curtainClock = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "prayerCurtainClock",
    )

    val burstProgress = remember { Animatable(0f) }
    LaunchedEffect(tapTrigger, interactive) {
        if (!interactive || tapTrigger <= 0) return@LaunchedEffect
        burstProgress.snapTo(0.001f)
        burstProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = if (animationsEnabled) 1_650 else 550,
                easing = LinearEasing,
            ),
        )
        burstProgress.snapTo(0f)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val burst = burstProgress.value
        val burstEnv = if (burst > 0f) sin(burst * PI).toFloat().coerceIn(0f, 1f) else 0f

        // 1. 全屏祈愿流光幕（点击时提亮，待机时极轻柔呼吸）
        if (animationsEnabled && measuredStreams.isNotEmpty()) {
            val clock = curtainClock.value
            val baseBoost = if (interactive) (0.09f + burstEnv * 0.24f) else 0.07f
            for (i in streamSlots.indices) {
                val slot = streamSlots[i]
                val layout = measuredStreams[i % measuredStreams.size]
                val phase = (clock * slot.speedMultiplier + slot.phaseOffset) % 1f
                // 首尾羽化淡入淡出
                val edgeFade = sin(phase * PI).toFloat().coerceIn(0f, 1f)
                val alpha = (baseBoost * slot.depthAlpha * edgeFade).coerceIn(0f, 0.42f)
                if (alpha <= 0.008f) continue

                val x: Float
                val y: Float
                if (isEasternStyle) {
                    x = size.width * slot.xFraction - layout.size.width * 0.5f
                    // 自下而上缓缓升腾（如香烟/孔明灯）
                    y = size.height * (1.05f - phase * 1.18f) - layout.size.height * 0.5f
                } else {
                    // 斜向上漂浮的星尘字幕
                    x = size.width * (slot.xFraction + (phase - 0.5f) * 0.14f * slot.driftDir) -
                        layout.size.width * 0.5f
                    y = size.height * (0.96f - phase * 1.02f)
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

        // 2. 点击瞬间中上方呼吸浮现的主祈愿金句
        if (burst > 0f && measuredHighlight != null) {
            val quoteAlpha = sin(burst * PI).toFloat().coerceIn(0f, 1f)
            val riseY = size.height * (0.28f - burst * 0.08f)
            val quoteX = (size.width - measuredHighlight.size.width) * 0.5f
            val quoteScale = 0.90f + quoteAlpha * 0.14f
            translate(left = quoteX, top = riseY) {
                scale(
                    scale = quoteScale,
                    pivot = Offset(
                        measuredHighlight.size.width * 0.5f,
                        measuredHighlight.size.height * 0.5f,
                    ),
                ) {
                    drawText(
                        textLayoutResult = measuredHighlight,
                        color = accentColor.copy(alpha = quoteAlpha * 0.92f),
                    )
                }
            }
        }

        // 3. 单 Canvas 点击粒子爆发（零每帧分配）
        if (burst > 0f && animationsEnabled) {
            drawBlessingBurstParticles(
                type = type,
                progress = burst,
                accentColor = accentColor,
                secondaryColor = secondaryColor,
                particles = burstParticles,
                heartPath = heartPath,
            )
        }
    }
}

private data class PrayerStreamSlot(
    val xFraction: Float,
    val phaseOffset: Float,
    val speedMultiplier: Float,
    val scale: Float,
    val depthAlpha: Float,
    val driftDir: Float,
)

private data class BurstParticle(
    val angleRad: Float,
    val speedX: Float,
    val speedY: Float,
    val gravity: Float,
    val radiusDp: Float,
    val spinDeg: Float,
    val delayFraction: Float,
)

private fun buildPhrasePool(
    primary: String,
    secondary: String,
    highlight: String,
): List<String> {
    val rawCandidates = buildList {
        val cleanPrimary = primary.trim()
        if (cleanPrimary.isNotEmpty()) {
            // 将长心愿按标点拆成诗意短句流转
            val segments = cleanPrimary
                .split('，', '。', '、', '·', ',', '.', '\n', ' ')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (segments.isNotEmpty()) addAll(segments.map { it.take(10) })
            else add(cleanPrimary.take(10))
        }
        secondary.trim().takeIf { it.isNotEmpty() }?.let {
            it.split('·', '，', ',').map { s -> s.trim() }.filter { s -> s.isNotEmpty() }
                .forEach { seg -> add(seg.take(10)) }
        }
        highlight.trim().takeIf { it.isNotEmpty() }?.let { add(it.take(10)) }
    }.distinct()
    return rawCandidates.ifEmpty { listOf("✦") }
}

private fun toVerticalColumnText(text: String): String {
    val compact = text.replace(" ", "").take(8)
    return compact.toCharArray().joinToString("\n")
}

private fun buildStreamSlots(count: Int, isEasternStyle: Boolean): List<PrayerStreamSlot> {
    val rng = Random(if (isEasternStyle) 202601 else 202602)
    return List(count) { idx ->
        // 优先分布在左右两侧边缘（0.05..0.24 与 0.76..0.95），避开屏幕中央形象主体
        val isLeft = idx % 2 == 0
        val xFraction = if (isLeft) {
            0.06f + rng.nextFloat() * 0.20f
        } else {
            0.74f + rng.nextFloat() * 0.20f
        }
        val depth = 0.55f + rng.nextFloat() * 0.60f
        PrayerStreamSlot(
            xFraction = xFraction,
            phaseOffset = (idx.toFloat() / count) + rng.nextFloat() * 0.08f,
            speedMultiplier = 0.72f + rng.nextFloat() * 0.65f,
            scale = 0.78f + (depth - 0.55f) * 0.48f,
            depthAlpha = depth,
            driftDir = if (isLeft) 1f else -1f,
        )
    }
}

private fun buildBurstParticles(count: Int): List<BurstParticle> {
    val rng = Random(202609)
    return List(count) { idx ->
        val angle = (idx.toFloat() / count) * (2f * PI.toFloat()) + rng.nextFloat() * 0.25f
        BurstParticle(
            angleRad = angle,
            speedX = (rng.nextFloat() * 1.1f - 0.55f),
            speedY = -(0.35f + rng.nextFloat() * 0.45f),
            gravity = 1.35f + rng.nextFloat() * 0.5f,
            radiusDp = 3f + rng.nextFloat() * 5.5f,
            spinDeg = (120f + rng.nextFloat() * 240f) * if (idx % 2 == 0) 1f else -1f,
            delayFraction = rng.nextFloat() * 0.14f,
        )
    }
}

private fun buildUnitHeartPath(): Path = Path().apply {
    moveTo(0f, 0.85f)
    cubicTo(-1.1f, 0.2f, -0.95f, -0.75f, 0f, -0.25f)
    cubicTo(0.95f, -0.75f, 1.1f, 0.2f, 0f, 0.85f)
    close()
}

private fun DrawScope.drawBlessingBurstParticles(
    type: BlessingType,
    progress: Float,
    accentColor: Color,
    secondaryColor: Color,
    particles: List<BurstParticle>,
    heartPath: Path,
) {
    val originX = size.width * 0.5f
    val originY = size.height * 0.46f

    when (type) {
        BlessingType.WOODEN_FISH,
        BlessingType.HAMSA,
        BlessingType.ANGEL,
        -> {
            // 柔和扩散光环 + 环绕星点
            val stroke = Stroke(width = 2.dp.toPx())
            repeat(3) { ring ->
                val phase = (progress * 1.45f - ring * 0.16f).coerceIn(0f, 1f)
                if (phase > 0f && phase < 1f) {
                    drawCircle(
                        color = accentColor.copy(alpha = (1f - phase) * (1f - phase) * 0.32f),
                        radius = size.minDimension * (0.08f + phase * 0.46f),
                        center = Offset(originX, originY),
                        style = stroke,
                    )
                }
            }
            for (i in particles.indices) {
                val p = particles[i]
                val t = ((progress - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val dist = size.minDimension * (0.10f + t * 0.38f)
                val x = originX + cos(p.angleRad) * dist
                val y = originY + sin(p.angleRad) * dist
                val alpha = sin(t * PI).toFloat() * 0.65f
                drawCircle(
                    color = if (i % 2 == 0) accentColor.copy(alpha = alpha)
                    else secondaryColor.copy(alpha = alpha),
                    radius = p.radiusDp.dp.toPx() * 0.45f,
                    center = Offset(x, y),
                )
            }
        }

        BlessingType.INCENSE -> {
            // 袅袅轻烟自中下缓缓升腾
            val baseY = size.height * 0.62f
            for (i in particles.indices) {
                val p = particles[i]
                val t = ((progress - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val col = (i % 3) - 1
                val wave = sin((t * 3.5f + col) * PI).toFloat() * 20.dp.toPx()
                val x = originX + col * 24.dp.toPx() + wave
                val y = baseY - t * size.height * 0.48f
                val alpha = sin(t * PI).toFloat() * 0.22f
                drawCircle(
                    color = secondaryColor.copy(alpha = alpha),
                    radius = (p.radiusDp + t * 8f).dp.toPx(),
                    center = Offset(x, y),
                )
            }
        }

        BlessingType.CUPID -> {
            // 爱心流光升腾
            for (i in particles.indices) {
                val p = particles[i]
                val t = ((progress - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val x = originX + size.width * p.speedX * 0.45f * t
                val y = originY + size.height * p.speedY * 0.65f * t
                val alpha = sin(t * PI).toFloat() * 0.78f
                val r = (p.radiusDp * 1.4f).dp.toPx()
                translate(left = x, top = y) {
                    rotate(degrees = p.spinDeg * 0.2f * t, pivot = Offset.Zero) {
                        scale(scale = r, pivot = Offset.Zero) {
                            drawPath(heartPath, color = accentColor.copy(alpha = alpha))
                        }
                    }
                }
            }
        }

        BlessingType.WEALTH_GOD,
        BlessingType.LUCKY_CAT,
        BlessingType.HORSESHOE,
        -> {
            // 金币/星芒抛物线散落
            for (i in particles.indices) {
                val p = particles[i]
                val t = ((progress - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val x = originX + size.width * p.speedX * 0.62f * t
                val y = originY + size.height * (p.speedY * t + 0.5f * p.gravity * t * t)
                val alpha = if (t > 0.8f) ((1f - t) / 0.2f) * 0.85f else 0.85f
                val r = p.radiusDp.dp.toPx()
                translate(left = x, top = y) {
                    rotate(degrees = p.spinDeg * t, pivot = Offset.Zero) {
                        drawOval(
                            color = if (i % 3 == 0) secondaryColor.copy(alpha = alpha)
                            else accentColor.copy(alpha = alpha),
                            topLeft = Offset(-r, -r * 0.65f),
                            size = Size(r * 2f, r * 1.3f),
                        )
                    }
                }
            }
        }

        else -> {
            // 观音/四叶草/捕梦网/许愿骨：花瓣与星尘上扬
            for (i in particles.indices) {
                val p = particles[i]
                val t = ((progress - p.delayFraction) / (1f - p.delayFraction)).coerceIn(0f, 1f)
                if (t <= 0f || t >= 1f) continue
                val x = originX + size.width * p.speedX * 0.52f * t
                val y = originY + size.height * p.speedY * 0.65f * t
                val alpha = sin(t * PI).toFloat() * 0.72f
                val r = p.radiusDp.dp.toPx()
                translate(left = x, top = y) {
                    rotate(degrees = p.spinDeg * 0.35f * t, pivot = Offset.Zero) {
                        drawOval(
                            color = if (i % 2 == 0) accentColor.copy(alpha = alpha)
                            else secondaryColor.copy(alpha = alpha),
                            topLeft = Offset(-r * 0.55f, -r),
                            size = Size(r * 1.1f, r * 2f),
                        )
                    }
                }
            }
        }
    }
}
