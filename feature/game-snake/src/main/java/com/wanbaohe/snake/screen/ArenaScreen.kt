package com.wanbaohe.snake.screen

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.snake.R
import com.wanbaohe.snake.component.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.*

@Composable
internal fun GameSwitch(infinite: Boolean, switch: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (arena in listOf(false, true)) {
            val active = arena == infinite
            GlassButton(
                onClick = { if (!active) switch() },
                modifier = Modifier.weight(1f),
                color = if (active) colors.primaryContainer else colors.surfaceContainer,
                contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                borderWidth = 0.dp,
                contentPadding = PaddingValues(6.dp),
            ) { Text(stringResource(if (arena) R.string.snake_arena else R.string.snake_classic_game)) }
        }
    }
}

private class HeadSteerState {
    var active = false
    var pointerInCanvas = Offset.Zero
    var headCenterInCanvas = Offset.Zero
    var canvasOffsetInRoot = Offset.Zero
    var contentOffsetInRoot = Offset.Zero
}

@Composable
internal fun ArenaScreen(component: SnakeComponent) {
    var world by remember { mutableStateOf(component.arena) }
    val hero = world.hero
    var playing by remember { mutableStateOf(false) }
    val muted by remember(component) { component.uiState.map { it.soundMuted }.distinctUntilChanged() }
        .collectAsState(component.uiState.value.soundMuted)
    val sound = rememberSound(component, playing, muted)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val steerDeadzonePx = remember(density) { with(density) { 9.dp.toPx() } }
    val steerRingRadiusPx = remember(density) { with(density) { 54.dp.toPx() } }
    val steer = remember { HeadSteerState() }
    val frame = remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                playing = false
                world.boosting = false
                steer.active = false
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(world, playing) {
        if (!playing) {
            world.boosting = false
            steer.active = false
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        var lastKillSeq = world.hapticKillSeq
        var lastRescueSeq = world.hapticRescueSeq
        while (hero.alive) {
            val now = withFrameNanos { it }
            var dt = ((now - last) / 1e9f).coerceIn(0f, .06f)
            last = now
            val length = hero.length
            val powers = hero.shield + hero.bonus + hero.magnet
            while (dt > 0f && hero.alive) {
                val step = min(dt, .016f)
                world.tick(step)
                dt -= step
            }
            if (world.hapticKillSeq != lastKillSeq) {
                lastKillSeq = world.hapticKillSeq
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else if (world.hapticRescueSeq != lastRescueSeq) {
                lastRescueSeq = world.hapticRescueSeq
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            when {
                !world.reached && hero.length >= world.goal -> {
                    component.checkGoal()
                    sound.play("win")
                }
                !hero.alive -> sound.play("game_over")
                hero.shield + hero.bonus + hero.magnet > powers -> sound.play("shield_gain")
                hero.length > length -> sound.play(if (hero.length - length > 2) "phase_change" else "near_miss")
            }
            frame.intValue++
        }
        world.boosting = false
        steer.active = false
        component.finishArena()
        playing = false
    }

    val colors = MaterialTheme.colorScheme
    val palette = remember(colors) { ArenaPalette(colors) }

    BaseScreen(
        title = stringResource(R.string.snake_arena),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        ),
        onGoBack = component.onGoBack,
        isBackHandler = false,
        showNavigationBarsPadding = false,
        actions = {
            GlassIconButton(onClick = component::toggleSoundMuted) {
                Icon(
                    Icons.Outlined.LineMusicNote,
                    stringResource(if (muted) R.string.snake_sound_off else R.string.snake_sound_on),
                    tint = if (muted) colors.outline else colors.primary,
                )
            }
            GlassIconButton(onClick = { playing = false }) {
                Icon(Icons.Outlined.LinePauseBars, stringResource(R.string.snake_pause))
            }
        },
        background = {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { steer.canvasOffsetInRoot = it.positionInRoot() },
            ) {
                frame.intValue
                steer.headCenterInCanvas = center
                paintArena(world, palette, steer, steerRingRadiusPx)
            }
        },
        content = {
            if (playing) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .systemGestureExclusion()
                        .onGloballyPositioned { steer.contentOffsetInRoot = it.positionInRoot() }
                        .pointerInput(world) {
                            fun aimAt(localPos: Offset) {
                                val inCanvas = localPos + (steer.contentOffsetInRoot - steer.canvasOffsetInRoot)
                                steer.pointerInCanvas = inCanvas
                                val dx = inCanvas.x - steer.headCenterInCanvas.x
                                val dy = inCanvas.y - steer.headCenterInCanvas.y
                                if (dx * dx + dy * dy > steerDeadzonePx * steerDeadzonePx) {
                                    hero.target = atan2(dy, dx)
                                }
                            }
                            awaitEachGesture {
                                // 双击检测也会消费按下事件，转向需要同时观察同一根手指。
                                val down = awaitFirstDown(requireUnconsumed = false)
                                steer.active = true
                                aimAt(down.position)
                                val pointerId = down.id
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    aimAt(change.position)
                                    if (!change.pressed) break
                                }
                                steer.active = false
                            }
                        }
                        .pointerInput(world) {
                            detectTapGestures(onDoubleTap = { world.triggerBurstBoost() })
                        },
                )
            }
        },
        foreground = {
            if (playing) {
                ArenaHud(
                    world = world,
                    frame = frame,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, bottom = 16.dp),
                )
                ArenaBoostButton(
                    world = world,
                    frame = frame,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 16.dp),
                )
            } else {
                val fresh = world.elapsed == 0f
                SnakeDialog(
                    title = stringResource(
                        when {
                            !hero.alive -> R.string.snake_game_over_title
                            fresh -> R.string.snake_arena
                            else -> R.string.snake_paused_title
                        },
                    ),
                    primaryLabel = stringResource(
                        when {
                            !hero.alive -> R.string.snake_restart
                            fresh -> R.string.snake_start
                            else -> R.string.snake_resume
                        },
                    ),
                    primaryIcon = Icons.Outlined.LinePlay,
                    onPrimary = {
                        if (!hero.alive) {
                            component.restartArena()
                            world = component.arena
                        }
                        playing = true
                    },
                    onBack = component.onGoBack,
                    onSystemBack = { if (!fresh && hero.alive) playing = true else component.onGoBack() },
                ) {
                    GameSwitch(true, component::switchGame)
                    Text(stringResource(R.string.snake_arena_hint))
                    if (!fresh) Text(stats(world.hero.length, world.score))
                    Text(stringResource(R.string.snake_best_value, component.arenaBest))
                    if (world.reached) {
                        Text(stringResource(R.string.snake_milestone_reached_short))
                    } else if (world.points > 0) {
                        Text(stringResource(R.string.snake_milestone_reward_hint, world.goal, world.points))
                    }
                }
            }
        },
    )
    BackHandler(playing) { playing = false }
}

@Composable
private fun stats(length: Int, score: Int) =
    stringResource(R.string.snake_length_label) + " " + length +
        "   ·   " + stringResource(R.string.snake_score_label) + " " + score

private data class ArenaStats(
    val length: Int,
    val score: Int,
    val shield: Int,
    val magnet: Int,
    val bonus: Int,
    val reached: Boolean,
)

@Composable
private fun ArenaHud(world: Arena, frame: IntState, modifier: Modifier) {
    val status by remember(world) {
        derivedStateOf {
            frame.intValue
            val h = world.hero
            ArenaStats(
                length = h.length,
                score = world.score,
                shield = ceil(h.shield).toInt(),
                magnet = ceil(h.magnet).toInt(),
                bonus = ceil(h.bonus).toInt(),
                reached = world.reached,
            )
        }
    }
    val progress = ((status.length - 14f) / max(1f, (world.goal - 14f))).coerceIn(0f, 1f)
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 176.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stats(status.length, status.score),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val powers = buildString {
                if (status.shield > 0) append("  S:${status.shield}s")
                if (status.magnet > 0) append("  M:${status.magnet}s")
                if (status.bonus > 0) append("  ×2:${status.bonus}s")
            }
            Text(
                text = (if (status.reached) {
                    stringResource(R.string.snake_milestone_reached_short)
                } else {
                    stringResource(R.string.snake_milestone_short, status.length, world.goal)
                }) + powers,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassLinearProgressIndicator(
                progress = { if (status.reached) 1f else progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ArenaBoostButton(world: Arena, frame: IntState, modifier: Modifier) {
    val active by remember(world) {
        derivedStateOf {
            frame.intValue
            world.isBoosting
        }
    }
    val enabled by remember(world) {
        derivedStateOf {
            frame.intValue
            world.hero.length > 5
        }
    }
    val colors = MaterialTheme.colorScheme
    GlassSurface(
        modifier = modifier
            .size(56.dp)
            .pointerInput(world) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    world.boosting = true
                    waitForUpOrCancellation()
                    world.boosting = false
                }
            },
        style = if (active) GlassStyle.Medium else GlassStyle.Thin,
        shape = CircleShape,
        color = if (active) colors.primaryContainer else colors.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.LineFlashOn,
                contentDescription = null,
                tint = when {
                    !enabled -> colors.outline
                    active -> colors.onPrimaryContainer
                    else -> colors.onSurface
                },
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

private class ArenaPalette(val theme: ColorScheme) {
    private val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(theme.primary.toArgb(), it) }
    private fun tone(angle: Float) =
        Color.hsv((hsv[0] + angle) % 360, hsv[1].coerceIn(.52f, .88f), hsv[2].coerceIn(.66f, .96f))

    val accents = listOf(theme.primary, tone(55f), tone(180f), tone(290f))
    val rivals = listOf(tone(125f), tone(215f), tone(330f), theme.tertiary)
    val gridDot = theme.onSurfaceVariant.copy(alpha = 0.14f)
    val joyRing = theme.onSurface.copy(alpha = 0.16f)
    val joyThumb = theme.primary.copy(alpha = 0.36f)

    // 预计算蛇身条纹色调查找表，消除每节实时 sin() 与 lerp() 开销
    private val stripeTableSize = 18
    val heroStripes = buildStripeLut(theme.primary)
    val errorStripes = buildStripeLut(theme.error)
    val accentStripes = accents.map(::buildStripeLut)
    val rivalStripes = rivals.map(::buildStripeLut)

    private fun buildStripeLut(base: Color): Array<Color> = Array(stripeTableSize) { idx ->
        val t = .16f + .15f * sin(idx * (2f * PI.toFloat() / stripeTableSize))
        lerp(base, theme.surface, t)
    }

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        color = theme.onSurface.toArgb()
    }
    val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val shieldPath = Path()
    val threatPath = Path()
}

private fun DrawScope.paintArena(
    world: Arena,
    p: ArenaPalette,
    steer: HeadSteerState,
    steerRingRadiusPx: Float,
) {
    val h = world.hero
    val scale = size.minDimension / (420f + min(260f, sqrt(h.length.toFloat()) * 9))
    val cx = center.x
    val cy = center.y

    fun pointX(x: Float) = cx + (x - h.x) * scale
    fun pointY(y: Float) = cy + (y - h.y) * scale
    fun visible(vx: Float, vy: Float, r: Float) =
        vx >= -r && vx <= size.width + r && vy >= -r && vy <= size.height + r

    // 1. 轻背景点阵：提供明确的速度与位移参照
    val gridStep = 80f
    val halfW = size.width / (2f * scale) + gridStep
    val halfH = size.height / (2f * scale) + gridStep
    val startX = floor((h.x - halfW) / gridStep) * gridStep
    val endX = h.x + halfW
    val startY = floor((h.y - halfH) / gridStep) * gridStep
    val endY = h.y + halfH
    val dotR = max(1.4f, 1.9f * scale)
    var gy = startY
    while (gy <= endY) {
        val sy = pointY(gy)
        var gx = startX
        while (gx <= endX) {
            drawCircle(p.gridDot, dotR, Offset(pointX(gx), sy))
            gx += gridStep
        }
        gy += gridStep
    }

    // 2. 掉落物（普通光点 / 高价值击杀残骸 / 道具）
    for (d in world.drops) {
        val vx = pointX(d.x)
        val vy = pointY(d.y)
        if (!visible(vx, vy, 16f * scale)) continue
        val at = Offset(vx, vy)
        val color = p.accents[d.prize.ordinal]
        when {
            d.prize != Prize.Food -> {
                val r = 12f * scale
                drawCircle(color, r * 1.45f, at, alpha = .16f)
                drawCircle(color, r, at)
                drawPrizeBadge(at, r * 0.72f, d.prize, p)
            }
            d.value > 1 -> {
                val r = 5.6f * scale
                drawCircle(color, r * 1.7f, at, alpha = .20f)
                drawCircle(color, r, at)
            }
            else -> {
                drawCircle(color, 3.6f * scale, at)
            }
        }
    }

    // 3. 蛇体（动态 LOD 抽稀 + 预计算条纹色表）
    for (index in world.snakes.indices.reversed()) {
        val s = world.snakes[index]
        if (!s.alive) continue
        val hx = pointX(s.x)
        val hy = pointY(s.y)
        val head = Offset(hx, hy)
        val r = s.radius * scale
        val color = when {
            s === h -> p.theme.primary
            s.prize != Prize.Food -> p.accents[s.prize.ordinal]
            s.length > h.length -> p.theme.error
            else -> p.rivals[index % p.rivals.size]
        }
        val stripes = when {
            s === h -> p.heroStripes
            s.prize != Prize.Food -> p.accentStripes[s.prize.ordinal]
            s.length > h.length -> p.errorStripes
            else -> p.rivalStripes[index % p.rivalStripes.size]
        }

        val segs = s.segments
        val progress = s.trailProgress
        var i = segs - 1
        while (i > 0) {
            val x = s.px(i)
            val y = s.py(i)
            val vx = pointX(x + (s.px(i - 1) - x) * progress)
            val vy = pointY(y + (s.py(i - 1) - y) * progress)
            if (!visible(vx, vy, r)) {
                if (i >= 31 && !visible(vx, vy, r + 32f * 6f * scale)) {
                    i -= 31
                } else {
                    i--
                }
                continue
            }
            val segRadius = s.bodyRadius(i) * scale
            val shade = stripes[i % stripes.size]
            drawCircle(shade, segRadius, Offset(vx, vy))
            if (s === h) {
                drawCircle(Color.White, segRadius * .62f,
                    Offset(vx - segRadius * .18f, vy - segRadius * .24f), alpha = .12f)
            }
            i--
        }

        if (!visible(hx, hy, 3f * r)) continue
        if (s === h && world.isBoosting) {
            drawCircle(color, 2.25f * r, head, alpha = .14f)
        }
        if (s.shield > 0f) {
            drawCircle(p.accents[1], 1.42f * r, head, style = Stroke(2.2f * scale))
        }
        if (s === h) {
            drawCircle(color, 1.8f * r, head, alpha = .18f)
            if (world.rescueFlash > 0f) {
                val expand = 1.6f + (1f - world.rescueFlash) * 2.4f
                drawCircle(
                    color = p.accents[1],
                    radius = expand * r,
                    center = head,
                    alpha = world.rescueFlash * 0.7f,
                    style = Stroke(3f * scale),
                )
            }
        }
        drawCircle(color, r, head)
        val dirX = cos(s.angle)
        val dirY = sin(s.angle)
        for (side in -1..1 step 2) {
            val ex = hx + dirX * (.39f * r) - dirY * (.43f * r * side)
            val ey = hy + dirY * (.39f * r) + dirX * (.43f * r * side)
            drawCircle(Color.White, .31f * r, Offset(ex, ey))
            val pupil = Offset(ex + dirX * (.09f * r), ey + dirY * (.09f * r))
            drawCircle(Color.Black, .19f * r, pupil)
            drawCircle(Color.White, .065f * r, pupil - Offset(.05f * r, .06f * r))
        }
        if (s.prize != Prize.Food) {
            drawPrizeBadge(Offset(hx, hy - 1.9f * r), max(7f * scale, r * 0.55f), s.prize, p)
        } else if (s !== h) {
            // 对手蛇头上方显示简短长度数字，方便判断能否反杀
            p.labelPaint.textSize = max(10f, 11.5f * scale)
            p.labelPaint.color = if (s.length > h.length) p.theme.error.toArgb() else p.theme.onSurfaceVariant.toArgb()
            drawContext.canvas.nativeCanvas.drawText(s.length.toString(), hx, hy - 1.35f * r, p.labelPaint)
        }
    }

    // 4. 击杀粒子与飘字反馈
    for (pt in world.particles) {
        if (pt.life <= 0f) continue
        val vx = pointX(pt.x)
        val vy = pointY(pt.y)
        if (!visible(vx, vy, 12f * scale)) continue
        val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(
            color = p.accents[pt.colorIndex % p.accents.size],
            radius = pt.radius * scale * (0.4f + 0.6f * ratio),
            center = Offset(vx, vy),
            alpha = ratio * 0.85f,
        )
    }
    for (pop in world.popups) {
        if (pop.life <= 0f) continue
        val vx = pointX(pop.x)
        val vy = pointY(pop.y)
        if (!visible(vx, vy, 36f * scale)) continue
        val ratio = (pop.life / pop.maxLife).coerceIn(0f, 1f)
        p.popupPaint.textSize = max(13f, 15f * scale)
        p.popupPaint.color = p.accents[pop.accentIndex % p.accents.size].copy(alpha = ratio).toArgb()
        drawContext.canvas.nativeCanvas.drawText(pop.text, vx, vy, p.popupPaint)
    }

    // 5. 视野外附近大蛇边缘预警箭头
    val margin = 22f
    val halfScreenW = size.width * 0.5f - margin
    val halfScreenH = size.height * 0.5f - margin
    for (i in 1 until world.snakes.size) {
        val s = world.snakes[i]
        if (!s.alive || s.length <= h.length) continue
        val dx = s.x - h.x
        val dy = s.y - h.y
        val distSq = dx * dx + dy * dy
        if (distSq > 460f * 460f) continue
        val vx = cx + dx * scale
        val vy = cy + dy * scale
        if (visible(vx, vy, s.radius * scale)) continue
        val dirX = vx - cx
        val dirY = vy - cy
        val tx = if (abs(dirX) > 1e-3f) halfScreenW / abs(dirX) else Float.MAX_VALUE
        val ty = if (abs(dirY) > 1e-3f) halfScreenH / abs(dirY) else Float.MAX_VALUE
        val t = min(tx, ty)
        val ex = cx + dirX * t
        val ey = cy + dirY * t
        val ang = atan2(dirY, dirX)
        val prox = (1f - sqrt(distSq) / 460f).coerceIn(0.25f, 1f)
        val tip = 10f
        val wing = 6.5f
        val c = cos(ang)
        val sn = sin(ang)
        p.threatPath.reset()
        p.threatPath.moveTo(ex + c * tip, ey + sn * tip)
        p.threatPath.lineTo(ex - c * wing - sn * wing, ey - sn * wing + c * wing)
        p.threatPath.lineTo(ex - c * wing + sn * wing, ey - sn * wing - c * wing)
        p.threatPath.close()
        drawPath(p.threatPath, color = p.theme.error.copy(alpha = 0.35f + 0.5f * prox))
    }

    // 6. 以蛇头为中心的指向摇杆反馈（指哪游哪）
    if (steer.active) {
        val dx = steer.pointerInCanvas.x - cx
        val dy = steer.pointerInCanvas.y - cy
        val dist = sqrt(dx * dx + dy * dy)
        val ringR = max(steerRingRadiusPx, h.radius * scale * 2.4f)
        drawCircle(p.joyRing, ringR, Offset(cx, cy), style = Stroke(width = 2.2f))
        if (dist > 1f) {
            val nx = dx / dist
            val ny = dy / dist
            val onRing = Offset(cx + nx * ringR, cy + ny * ringR)
            if (dist > ringR) {
                drawLine(p.joyRing, onRing, steer.pointerInCanvas, strokeWidth = 1.6f, cap = StrokeCap.Round)
            }
            drawCircle(p.joyThumb, 9f, onRing)
            drawCircle(p.joyRing, 14f, steer.pointerInCanvas)
        }
    }
}

private fun DrawScope.drawPrizeBadge(center: Offset, sizeR: Float, prize: Prize, p: ArenaPalette) {
    val ink = p.theme.surface
    val stroke = Stroke(width = max(1.6f, sizeR * 0.24f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (prize) {
        Prize.Shield -> {
            p.shieldPath.reset()
            p.shieldPath.moveTo(center.x, center.y - sizeR * 0.82f)
            p.shieldPath.lineTo(center.x + sizeR * 0.72f, center.y - sizeR * 0.42f)
            p.shieldPath.lineTo(center.x + sizeR * 0.58f, center.y + sizeR * 0.34f)
            p.shieldPath.lineTo(center.x, center.y + sizeR * 0.85f)
            p.shieldPath.lineTo(center.x - sizeR * 0.58f, center.y + sizeR * 0.34f)
            p.shieldPath.lineTo(center.x - sizeR * 0.72f, center.y - sizeR * 0.42f)
            p.shieldPath.close()
            drawPath(p.shieldPath, color = ink, style = stroke)
        }
        Prize.Magnet -> {
            val w = sizeR * 1.1f
            drawArc(
                color = ink,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - w * 0.5f, center.y - w * 0.25f),
                size = Size(w, w),
                style = stroke,
            )
            drawLine(ink, Offset(center.x - w * 0.5f, center.y - sizeR * 0.55f), Offset(center.x - w * 0.5f, center.y + w * 0.25f), stroke.width, StrokeCap.Round)
            drawLine(ink, Offset(center.x + w * 0.5f, center.y - sizeR * 0.55f), Offset(center.x + w * 0.5f, center.y + w * 0.25f), stroke.width, StrokeCap.Round)
        }
        Prize.Double -> {
            p.labelPaint.textSize = max(9f, sizeR * 1.45f)
            p.labelPaint.color = ink.toArgb()
            drawContext.canvas.nativeCanvas.drawText("×2", center.x, center.y + sizeR * 0.48f, p.labelPaint)
        }
        Prize.Food -> Unit
    }
}
