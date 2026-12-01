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

package com.shifenmiao.lifetime.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.domain.LifeTimeData
import com.shifenmiao.lifetime.domain.RemainingLifeData
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class TimeDisplayMode {
    PAST, REMAINING
}

/**
 * 设计稿口径：内容区宽 330dp、卡片高 430dp。
 * 字号按内容区宽度相对 330dp 缩放。窄屏（不超过设计宽）高度保持 430dp；
 * 宽屏按同一比例拉高，否则字号变大后年 / 天 / 时分秒会叠在固定高度里。
 */
private val HeroDesignWidth = 330.dp
private val HeroCardHeight = 430.dp

/**
 * 时光沙漏主视觉卡。
 *
 * 视觉分层（自下而上）：
 *  1. GlassCard（GlassStyle.Medium）玻璃底
 *  2. Canvas 沙漏轮廓（使用主题语义色，适配浅/深色与动态取色）+ 零分配粒子下落动画（离屏自动暂停）
 *  3. 文本层：按卡片高度比例分段叠放（可点击模式胶囊 → 年 → 天 → 时分秒）
 *
 * 点击整体区域切换 PAST / REMAINING。
 */
@Composable
fun HourglassHeroCard(
    pastTimeData: LifeTimeData,
    remainingLifeData: RemainingLifeData,
    displayMode: TimeDisplayMode,
    onToggleMode: () -> Unit,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
) {
    val yearsLabel = stringResource(R.string.lifetime_unit_years)
    val daysLabel = stringResource(R.string.lifetime_unit_days)
    val hoursLabel = stringResource(R.string.lifetime_unit_hours)
    val minutesLabel = stringResource(R.string.lifetime_unit_minutes)
    val secondsLabel = stringResource(R.string.lifetime_unit_seconds)
    val pastLabel = stringResource(R.string.lifetime_time_card_label)
    val remainingLabel = stringResource(R.string.lifetime_remaining_time_label)

    val primary = MaterialTheme.colorScheme.onPrimaryContainer
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val sandColor = MaterialTheme.colorScheme.onPrimaryContainer

    GlassCard(
        onClick = onToggleMode,
        modifier = modifier,
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Medium,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val contentWidth = (maxWidth - OneBoxDesignSystem.cardPadding * 2).coerceAtLeast(1.dp)
            val scale = (contentWidth / HeroDesignWidth).coerceIn(0.85f, 1.25f)
            val viewportHeight = LocalConfiguration.current.screenHeightDp.dp
            val cardHeight = (HeroCardHeight * scale).coerceAtMost(viewportHeight * 0.55f)
            val typeScale = cardHeight / HeroCardHeight

            Box(modifier = Modifier.fillMaxWidth().height(cardHeight)) {
                HourglassBackdrop(
                    modifier = Modifier.fillMaxSize(),
                    primary = primary,
                    outlineColor = outlineColor,
                    sandColor = sandColor,
                    isVisible = isVisible,
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = OneBoxDesignSystem.cardPadding),
                ) {
                    val density = LocalDensity.current
                    val textMeasurer = rememberTextMeasurer()
                    // 沙漏高度按 dp 封顶，字号随系统 fontScale 最多温和放大到 1.25×，
                    // 避免 2.0× 大字体下时分秒互相碰撞或秒数标签被裁成 "Secon"
                    val fontScale = density.fontScale.coerceAtLeast(1f)
                    val effectiveTypeScale = typeScale * (fontScale.coerceAtMost(1.25f) / fontScale)

                    val labelSize = 13.sp * effectiveTypeScale
                    val yearsSize = 58.sp * effectiveTypeScale
                    val unitSize = 19.sp * effectiveTypeScale
                    val daysSize = 46.sp * effectiveTypeScale
                    val daysUnitSize = 18.sp * effectiveTypeScale
                    val clockSize = 36.sp * effectiveTypeScale
                    val clockUnitSize = 16.sp * effectiveTypeScale

                    val labelStyle = MaterialTheme.typography.labelSmall.copy(
                        fontSize = labelSize,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.5.sp,
                    )
                    val yearsValueStyle = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = yearsSize,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1).sp,
                    )
                    val yearsUnitStyle = MaterialTheme.typography.labelMedium.copy(
                        fontSize = unitSize,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.5.sp,
                    )
                    val daysValueStyle = yearsValueStyle.copy(
                        fontSize = daysSize,
                        letterSpacing = (-0.5).sp,
                    )
                    val daysUnitStyle = yearsUnitStyle.copy(
                        fontSize = daysUnitSize,
                    )
                    val clockValueStyle = MaterialTheme.typography.titleLarge.copy(
                        fontSize = clockSize,
                        fontWeight = FontWeight.Bold,
                    )
                    val clockUnitStyle = MaterialTheme.typography.labelSmall.copy(
                        fontSize = clockUnitSize,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp,
                    )

                    val labelHeight = remember(labelStyle) {
                        with(density) { textMeasurer.measure("Ag", labelStyle).size.height.toDp() + 12.dp }
                    }
                    val yearsValueHeight = remember(yearsValueStyle) {
                        with(density) { textMeasurer.measure("0", yearsValueStyle).size.height.toDp() }
                    }
                    val yearsUnitHeight = remember(yearsUnitStyle) {
                        with(density) { textMeasurer.measure("Ag", yearsUnitStyle).size.height.toDp() }
                    }
                    val daysValueHeight = remember(daysValueStyle) {
                        with(density) { textMeasurer.measure("0", daysValueStyle).size.height.toDp() }
                    }
                    val daysUnitHeight = remember(daysUnitStyle) {
                        with(density) { textMeasurer.measure("Ag", daysUnitStyle).size.height.toDp() }
                    }
                    val clockValueHeight = remember(clockValueStyle) {
                        with(density) { textMeasurer.measure("0", clockValueStyle).size.height.toDp() }
                    }
                    val clockUnitHeight = remember(clockUnitStyle) {
                        with(density) { textMeasurer.measure("Ag", clockUnitStyle).size.height.toDp() }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = displayMode,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(280))
                                    .togetherWith(fadeOut(animationSpec = tween(200)))
                            },
                            label = "hourglass_mode",
                        ) { mode ->
                            val isPast = mode == TimeDisplayMode.PAST
                            val modeLabel = if (isPast) pastLabel else remainingLabel
                            val modeYears = if (isPast) pastTimeData.years else remainingLifeData.years
                            val modeDays = if (isPast) pastTimeData.days else remainingLifeData.days
                            val modeHours = if (isPast) pastTimeData.hours else remainingLifeData.hours
                            val modeMinutes = if (isPast) pastTimeData.minutes else remainingLifeData.minutes
                            val modeSeconds = if (isPast) pastTimeData.seconds else remainingLifeData.seconds

                            Box(modifier = Modifier.fillMaxSize()) {
                                HeroTextBlock(
                                    cardHeight = cardHeight,
                                    contentHeight = labelHeight,
                                    centerFraction = 0.145f,
                                ) {
                                    GlassSurface(
                                        style = GlassStyle.Thin,
                                        shape = OneBoxDesignSystem.pillShape,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        borderWidth = 0.dp,
                                    ) {
                                        Text(
                                            text = modeLabel,
                                            style = labelStyle,
                                            color = onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                HeroTextBlock(
                                    cardHeight = cardHeight,
                                    contentHeight = yearsValueHeight + yearsUnitHeight,
                                    centerFraction = 0.310f,
                                ) {
                                    StackedTimeValue(
                                        value = modeYears,
                                        unit = yearsLabel,
                                        valueStyle = yearsValueStyle,
                                        unitStyle = yearsUnitStyle,
                                        color = primary,
                                        subColor = onSurfaceVariant,
                                    )
                                }

                                HeroTextBlock(
                                    cardHeight = cardHeight,
                                    contentHeight = daysValueHeight + daysUnitHeight,
                                    centerFraction = 0.595f,
                                ) {
                                    StackedTimeValue(
                                        value = modeDays,
                                        unit = daysLabel,
                                        valueStyle = daysValueStyle,
                                        unitStyle = daysUnitStyle,
                                        color = primary,
                                        subColor = onSurfaceVariant,
                                    )
                                }

                                HeroTextBlock(
                                    cardHeight = cardHeight,
                                    contentHeight = clockValueHeight + clockUnitHeight,
                                    centerFraction = 0.80f,
                                ) {
                                    HeroClockRow(
                                        hours = modeHours,
                                        hoursLabel = hoursLabel,
                                        minutes = modeMinutes,
                                        minutesLabel = minutesLabel,
                                        seconds = modeSeconds,
                                        secondsLabel = secondsLabel,
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        subColor = onSurfaceVariant,
                                        valueStyle = clockValueStyle,
                                        unitStyle = clockUnitStyle,
                                        spacing = 24.dp * typeScale,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTextBlock(
    cardHeight: Dp,
    contentHeight: Dp,
    centerFraction: Float,
    content: @Composable () -> Unit,
) {
    val top = (cardHeight * centerFraction - contentHeight / 2).coerceAtLeast(0.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = top),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

@Composable
private fun HeroClockRow(
    hours: Long,
    hoursLabel: String,
    minutes: Long,
    minutesLabel: String,
    seconds: Long,
    secondsLabel: String,
    valueColor: Color,
    subColor: Color,
    valueStyle: TextStyle,
    unitStyle: TextStyle,
    spacing: Dp,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        ClockBlock(hours, hoursLabel, valueColor, subColor, valueStyle, unitStyle)
        ClockBlock(minutes, minutesLabel, valueColor, subColor, valueStyle, unitStyle)
        ClockBlock(seconds, secondsLabel, valueColor, subColor, valueStyle, unitStyle)
    }
}

@Composable
private fun ClockBlock(
    value: Long,
    label: String,
    color: Color,
    subColor: Color,
    valueStyle: TextStyle,
    unitStyle: TextStyle,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString().padStart(2, '0'),
            style = valueStyle,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = unitStyle,
            color = subColor,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StackedTimeValue(
    value: Long,
    unit: String,
    valueStyle: TextStyle,
    unitStyle: TextStyle,
    color: Color,
    subColor: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = value.toString(),
            style = valueStyle,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Text(
            text = unit,
            style = unitStyle,
            color = subColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HourglassBackdrop(
    modifier: Modifier = Modifier,
    primary: Color,
    outlineColor: Color,
    sandColor: Color,
    isVisible: Boolean,
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }

        val geometry = remember(w, h) {
            HourglassGeometry(
                width = w,
                height = h,
                neckRatio = 0.46f,
                halfWidthTop = w * 0.44f,
                halfWidthNeck = w * 0.03f,
                halfWidthBottom = w * 0.44f,
            )
        }

        // 原地更新的可变粒子数组，消除每帧 34 次对象分配
        val particles = remember {
            val rng = Random(0xC0FFEE)
            Array(34) { index ->
                if (index < 8) {
                    SandParticle(
                        xRatio = (0.5f + (rng.nextFloat() - 0.5f) * 1.1f).coerceIn(0.08f, 0.92f),
                        yRatio = rng.nextFloat() * 0.40f,
                        speed = 0f,
                        phase = rng.nextFloat() * 6.28f,
                        size = 1.3f + rng.nextFloat() * 1.2f,
                    )
                } else {
                    SandParticle(
                        xRatio = (0.5f + (rng.nextFloat() - 0.5f) * 0.8f).coerceIn(0.08f, 0.92f),
                        yRatio = rng.nextFloat(),
                        speed = 0.17f + rng.nextFloat() * 0.16f,
                        phase = rng.nextFloat() * 6.28f,
                        size = 1.4f + rng.nextFloat() * 1.5f,
                    )
                }
            }
        }
        var frameTick by remember { mutableLongStateOf(0L) }

        // 卡片滚出视口时自动停止帧回调，避免离屏空转耗电
        LaunchedEffect(isVisible) {
            if (!isVisible) return@LaunchedEffect
            var lastFrame = 0L
            while (true) {
                withFrameNanos { frame ->
                    if (lastFrame == 0L) lastFrame = frame
                    val dt = ((frame - lastFrame).coerceAtLeast(0L)) / 1_000_000_000f
                    lastFrame = frame
                    if (dt in 0.001f..0.1f) {
                        for (particle in particles) {
                            if (particle.speed <= 0f) {
                                particle.phase += dt * 1.1f
                                continue
                            }
                            val gravity = when {
                                particle.yRatio < 0.36f -> 0.95f
                                particle.yRatio < 0.48f -> 1.55f
                                particle.yRatio < 0.84f -> 1.15f
                                else -> 0.5f
                            }
                            val nextY = particle.yRatio + particle.speed * gravity * dt
                            particle.phase += dt * 3.6f
                            if (nextY > 0.96f) {
                                particle.yRatio = nextY - 0.96f
                                particle.xRatio = (0.5f + (particle.xRatio - 0.5f) * 0.5f)
                                    .coerceIn(0.12f, 0.88f)
                            } else {
                                particle.yRatio = nextY
                            }
                        }
                        frameTick = frame
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringColor = outlineColor.copy(alpha = 0.85f)

            drawPath(
                path = geometry.topFill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.065f),
                        primary.copy(alpha = 0.055f),
                        primary.copy(alpha = 0.005f),
                    ),
                    startY = 0f,
                    endY = geometry.neckY,
                )
            )
            drawPath(
                path = geometry.bottomFill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.005f),
                        primary.copy(alpha = 0.015f),
                        primary.copy(alpha = 0.028f),
                    ),
                    startY = geometry.neckY,
                    endY = h,
                )
            )
            drawPath(
                path = geometry.outline,
                color = ringColor,
                style = Stroke(width = 1.4f),
            )

            drawSandParticles(
                particles = particles,
                geometry = geometry,
                sandColor = sandColor,
            )

            @Suppress("UNUSED_EXPRESSION")
            frameTick
        }
    }
}

private fun sharpEase(t: Float, exponent: Float = 3.2f): Float {
    val u = t.coerceIn(0f, 1f)
    val cosine = 0.5f - 0.5f * cos(PI.toFloat() * u)
    val steep = u.pow(exponent)
    return (cosine * 0.35f + steep * 0.65f).coerceIn(0f, 1f)
}

private class HourglassGeometry(
    val width: Float,
    val height: Float,
    neckRatio: Float,
    val halfWidthTop: Float,
    val halfWidthNeck: Float,
    val halfWidthBottom: Float,
) {
    val centerX: Float = width / 2f
    val neckY: Float = height * neckRatio
    val bottomY: Float = height * 0.945f
    val capBottomY: Float = bottomY + height * 0.022f

    fun halfWidthAt(y: Float): Float {
        return if (y <= neckY) {
            val t = (y / neckY.coerceAtLeast(1f)).coerceIn(0f, 1f)
            lerp(halfWidthTop, halfWidthNeck, sharpEase(t))
        } else {
            val t = ((bottomY - y) / (bottomY - neckY).coerceAtLeast(1f)).coerceIn(0f, 1f)
            lerp(halfWidthBottom, halfWidthNeck, sharpEase(t))
        }
    }

    private fun leftWallPoints(): List<Offset> {
        val pts = ArrayList<Offset>(20)
        for (i in 0..10) {
            val y = lerp(0f, neckY, i / 10f)
            pts.add(Offset(centerX - halfWidthAt(y), y))
        }
        for (i in 1..10) {
            val y = lerp(neckY, bottomY, i / 10f)
            pts.add(Offset(centerX - halfWidthAt(y), y))
        }
        return pts
    }

    private fun rightWallPoints(): List<Offset> {
        val pts = ArrayList<Offset>(20)
        for (i in 0..10) {
            val y = lerp(0f, neckY, i / 10f)
            pts.add(Offset(centerX + halfWidthAt(y), y))
        }
        for (i in 1..10) {
            val y = lerp(neckY, bottomY, i / 10f)
            pts.add(Offset(centerX + halfWidthAt(y), y))
        }
        return pts
    }

    private fun topBoundaryPoints(): List<Offset> {
        val pts = ArrayList<Offset>(22)
        for (i in 0..10) {
            val y = lerp(0f, neckY, i / 10f)
            pts.add(Offset(centerX - halfWidthAt(y), y))
        }
        for (i in 10 downTo 0) {
            val y = lerp(0f, neckY, i / 10f)
            pts.add(Offset(centerX + halfWidthAt(y), y))
        }
        return pts
    }

    private fun bottomCapPoints(): List<Offset> = listOf(
        Offset(centerX - halfWidthBottom * 0.45f, capBottomY),
        Offset(centerX + halfWidthBottom * 0.45f, capBottomY),
    )

    private fun bottomBoundaryPoints(): List<Offset> {
        val pts = ArrayList<Offset>(24)
        for (i in 0..10) {
            val y = lerp(neckY, bottomY, i / 10f)
            pts.add(Offset(centerX - halfWidthAt(y), y))
        }
        pts.addAll(bottomCapPoints())
        for (i in 10 downTo 0) {
            val y = lerp(neckY, bottomY, i / 10f)
            pts.add(Offset(centerX + halfWidthAt(y), y))
        }
        return pts
    }

    val topFill: Path = smoothPath(topBoundaryPoints())
    val bottomFill: Path = smoothPath(bottomBoundaryPoints())
    val outline: Path = smoothPath(
        leftWallPoints() + bottomCapPoints() + rightWallPoints().reversed()
    )
}

private fun smoothPath(points: List<Offset>): Path {
    require(points.size >= 2) { "smoothPath needs at least 2 points" }
    return Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 0 until points.size - 1) {
            val p0 = points[(i - 1).coerceAtLeast(0)]
            val p1 = points[i]
            val p2 = points[i + 1]
            val p3 = points[(i + 2).coerceAtMost(points.size - 1)]
            val c1x = p1.x + (p2.x - p0.x) / 6f
            val c1y = p1.y + (p2.y - p0.y) / 6f
            val c2x = p2.x - (p3.x - p1.x) / 6f
            val c2y = p2.y - (p3.y - p1.y) / 6f
            cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
        }
        close()
    }
}

private fun DrawScope.drawSandParticles(
    particles: Array<SandParticle>,
    geometry: HourglassGeometry,
    sandColor: Color,
) {
    for (particle in particles) {
        val y = particle.yRatio * geometry.height
        val streamOffset = (-0.075f + 0.055f * sin(PI.toFloat() * particle.yRatio)) * geometry.width
        val halfWidth = geometry.halfWidthAt(y).coerceAtLeast(geometry.halfWidthTop * 0.10f)
        val x = geometry.centerX + streamOffset + (particle.xRatio - 0.5f) * 2f * halfWidth * 0.55f

        val isHovering = particle.speed <= 0f
        val nearNeck = abs(y - geometry.neckY) < 10f
        val alpha = when {
            nearNeck -> 0.28f
            isHovering -> 0.24f + sin(particle.phase) * 0.08f
            else -> 0.42f
        }
        drawCircle(
            color = sandColor.copy(alpha = alpha.coerceIn(0.08f, 0.6f)),
            radius = particle.size,
            center = Offset(x, y),
        )
        drawCircle(
            color = sandColor.copy(alpha = alpha * 0.3f),
            radius = particle.size + 2f,
            center = Offset(x, y),
        )
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private class SandParticle(
    var xRatio: Float,
    var yRatio: Float,
    val speed: Float,
    var phase: Float,
    val size: Float,
)
