package com.wanbaohe.snake.screen

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.common.game.GameSoundCue
import com.wanbaohe.common.game.transparentGameTopBarColors
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.snake.R
import com.wanbaohe.snake.component.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.*

@Composable
internal fun GameSwitch(infinite: Boolean, switch: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    SoundEffectOnInteraction(enabled = false) {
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
}

private class HeadSteerState {
    var active = false
    var pointerInCanvas = Offset.Zero
    var anchorInCanvas = Offset.Zero
    var canvasOffsetInRoot = Offset.Zero
    var contentOffsetInRoot = Offset.Zero
}

private class ArenaKeySteerState {
    var up = false
    var down = false
    var left = false
    var right = false

    fun applyTo(world: Arena) {
        world.keySteerX = (if (right) 1f else 0f) - (if (left) 1f else 0f)
        world.keySteerY = (if (down) 1f else 0f) - (if (up) 1f else 0f)
    }

    fun clear(world: Arena) {
        up = false
        down = false
        left = false
        right = false
        world.keySteerX = 0f
        world.keySteerY = 0f
    }
}

@Composable
internal fun ArenaScreen(component: SnakeComponent) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight
        ArenaScreenContent(component, isWideLandscape)
    }
}

@Composable
private fun ArenaScreenContent(component: SnakeComponent, isWideLandscape: Boolean) {
    var world by remember { mutableStateOf(component.arena) }
    val hero = world.hero
    var playing by remember { mutableStateOf(false) }
    var reviewingDeath by remember(world) { mutableStateOf(false) }
    var deathFreeze by remember(world) { mutableStateOf(false) }
    var reviewPan by remember(world) { mutableStateOf(Offset.Zero) }
    val muted by remember(component) { component.uiState.map { it.soundMuted }.distinctUntilChanged() }
        .collectAsState(component.uiState.value.soundMuted)
    val sound = rememberSound(muted)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val steerDeadzonePx = remember(density) { with(density) { 8.dp.toPx() } }
    val steerRingRadiusPx = remember(density) { with(density) { 40.dp.toPx() } }
    val steer = remember { HeadSteerState() }
    val keys = remember { ArenaKeySteerState() }
    val focusRequester = remember { FocusRequester() }
    val frame = remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner, world) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                playing = false
                world.boosting = false
                steer.active = false
                keys.clear(world)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(world, playing) {
        if (!playing) {
            world.boosting = false
            steer.active = false
            keys.clear(world)
            return@LaunchedEffect
        }
        runCatching { focusRequester.requestFocus() }
        var last = withFrameNanos { it }
        var lastHapticKillSeq = world.hapticKillSeq
        var lastRescueSeq = world.hapticRescueSeq
        var lastEatSeq = world.lastEatEventSeq
        var lastPrizeSeq = world.lastPrizeEventSeq
        var lastKillSoundSeq = world.lastKillEventSeq
        while (hero.alive) {
            val now = withFrameNanos { it }
            var dt = ((now - last) / 1e9f).coerceIn(0f, .06f)
            last = now
            while (dt > 0f && hero.alive) {
                val step = min(dt, .016f)
                world.tick(step)
                dt -= step
            }
            if (world.keySteerX != 0f || world.keySteerY != 0f) {
                steer.active = false
            }
            if (world.hapticKillSeq != lastHapticKillSeq) {
                lastHapticKillSeq = world.hapticKillSeq
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (world.hapticRescueSeq != lastRescueSeq) {
                lastRescueSeq = world.hapticRescueSeq
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                sound.play(GameSoundCue.ShieldPulse)
            }
            if (world.lastEatEventSeq != lastEatSeq) {
                lastEatSeq = world.lastEatEventSeq
                val pan = ((world.comboCount % 5) - 2) * 0.18f
                sound.playPellet(combo = world.comboCount, pan = pan)
            }
            if (world.lastPrizeEventSeq != lastPrizeSeq) {
                lastPrizeSeq = world.lastPrizeEventSeq
                sound.play(GameSoundCue.PrizePickup)
            }
            if (world.lastKillEventSeq != lastKillSoundSeq) {
                lastKillSoundSeq = world.lastKillEventSeq
                sound.play(GameSoundCue.Impact(heavy = true))
            }
            if (!world.reached && hero.length >= world.goal) {
                component.checkGoal()
                sound.play(GameSoundCue.Victory)
            }
            frame.intValue++
        }
        world.boosting = false
        steer.active = false
        keys.clear(world)
        sound.play(GameSoundCue.GameOver)
        component.finishArena()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        // 先定格片刻让玩家看清被咬瞬间，再弹出结算弹窗
        deathFreeze = true
        playing = false
    }

    LaunchedEffect(world, deathFreeze) {
        if (!deathFreeze) return@LaunchedEffect
        delay(650L)
        deathFreeze = false
    }

    fun restartRun() {
        component.restartArena()
        world = component.arena
        keys.clear(world)
        reviewingDeath = false
        deathFreeze = false
        reviewPan = Offset.Zero
        playing = true
    }

    val colors = MaterialTheme.colorScheme
    val palette = remember(colors) { ArenaPalette(colors) }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                val downEvent = event.type == KeyEventType.KeyDown
                when (event.key) {
                    Key.W, Key.DirectionUp -> {
                        if (!playing) return@onPreviewKeyEvent false
                        keys.up = downEvent
                        keys.applyTo(world)
                        true
                    }
                    Key.S, Key.DirectionDown -> {
                        if (!playing) return@onPreviewKeyEvent false
                        keys.down = downEvent
                        keys.applyTo(world)
                        true
                    }
                    Key.A, Key.DirectionLeft -> {
                        if (!playing) return@onPreviewKeyEvent false
                        keys.left = downEvent
                        keys.applyTo(world)
                        true
                    }
                    Key.D, Key.DirectionRight -> {
                        if (!playing) return@onPreviewKeyEvent false
                        keys.right = downEvent
                        keys.applyTo(world)
                        true
                    }
                    Key.Spacebar -> {
                        if (!playing) return@onPreviewKeyEvent false
                        world.boosting = downEvent
                        true
                    }
                    Key.Escape, Key.P -> {
                        if (!downEvent) return@onPreviewKeyEvent true
                        when {
                            playing -> playing = false
                            reviewingDeath -> reviewingDeath = false
                            hero.alive && !deathFreeze && world.elapsed > 0f -> playing = true
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    }
                    else -> false
                }
            },
        title = stringResource(R.string.snake_arena),
        colors = transparentGameTopBarColors(),
        onGoBack = component.onGoBack,
        isBackHandler = false,
        showNavigationBarsPadding = false,
        actions = {
            SoundEffectOnInteraction(enabled = false) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassIconButton(onClick = component::toggleSoundMuted) {
                        Icon(
                            if (muted) Icons.Outlined.LineVolumeOff else Icons.Outlined.LineVolumeUp,
                            stringResource(if (muted) R.string.snake_sound_off else R.string.snake_sound_on),
                            tint = if (muted) colors.outline else colors.onPrimaryContainer,
                        )
                    }
                    if (playing) {
                        GlassIconButton(onClick = { playing = false }) {
                            Icon(Icons.Outlined.LinePauseBars, stringResource(R.string.snake_pause))
                        }
                    } else if (!hero.alive && reviewingDeath) {
                        GlassIconButton(onClick = { reviewingDeath = false }) {
                            Icon(Icons.Outlined.LineRestartAlt, stringResource(R.string.snake_show_result))
                        }
                    }
                }
            }
        },
        background = {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { steer.canvasOffsetInRoot = it.positionInRoot() },
            ) {
                frame.intValue
                paintArena(world, palette, steer, steerRingRadiusPx, reviewPan)
            }
        },
        content = {
            if (playing) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester)
                        .focusable()
                        .systemGestureExclusion()
                        .onGloballyPositioned { steer.contentOffsetInRoot = it.positionInRoot() }
                        .pointerInput(world) {
                            // 浮动摇杆：按下点为底座，按手指相对底座的方向转向；
                            // 手指超出半径时底座跟着拖，反向划动立刻生效。
                            // 轻点/双击不会改变方向，与“任意位置拖动转向”的提示一致。
                            fun toCanvas(localPos: Offset) =
                                localPos + (steer.contentOffsetInRoot - steer.canvasOffsetInRoot)
                            fun aimAt(localPos: Offset) {
                                val inCanvas = toCanvas(localPos)
                                steer.pointerInCanvas = inCanvas
                                var d = inCanvas - steer.anchorInCanvas
                                val dist = d.getDistance()
                                if (dist > steerRingRadiusPx) {
                                    steer.anchorInCanvas += d * (1f - steerRingRadiusPx / dist)
                                    d = inCanvas - steer.anchorInCanvas
                                }
                                if (dist > steerDeadzonePx) hero.target = atan2(d.y, d.x)
                            }
                            awaitEachGesture {
                                // 双击检测也会消费按下事件，转向需要同时观察同一根手指。
                                val down = awaitFirstDown(requireUnconsumed = false)
                                steer.active = true
                                steer.anchorInCanvas = toCanvas(down.position)
                                steer.pointerInCanvas = steer.anchorInCanvas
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
            } else if (!hero.alive && reviewingDeath) {
                // 回看模式下支持拖动画面，查看周围大蛇与被咬现场
                val maxPanPx = with(density) { 260.dp.toPx() }
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(world) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                reviewPan = Offset(
                                    x = (reviewPan.x + dragAmount.x).coerceIn(-maxPanPx, maxPanPx),
                                    y = (reviewPan.y + dragAmount.y).coerceIn(-maxPanPx, maxPanPx),
                                )
                            }
                        },
                )
            }
        },
        foreground = {
            if (playing || deathFreeze) {
                if (playing) {
                    ArenaRadar(
                        world = world,
                        frame = frame,
                        sizeDp = if (isWideLandscape) 108.dp else 84.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(
                                top = if (isWideLandscape) 58.dp else 62.dp,
                                end = if (isWideLandscape) 24.dp else 16.dp,
                            ),
                    )
                }
                ArenaHud(
                    world = world,
                    frame = frame,
                    spacious = isWideLandscape,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(
                            start = if (isWideLandscape) 24.dp else 16.dp,
                            bottom = if (isWideLandscape) 24.dp else 16.dp,
                        ),
                )
            }
            if (playing) {
                ArenaBoostButton(
                    world = world,
                    frame = frame,
                    sizeDp = if (isWideLandscape) 64.dp else 56.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(
                            end = if (isWideLandscape) 24.dp else 16.dp,
                            bottom = if (isWideLandscape) 24.dp else 16.dp,
                        ),
                )
            } else if (!hero.alive && reviewingDeath) {
                SoundEffectOnInteraction(enabled = false) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassButton(
                            onClick = { reviewingDeath = false },
                            color = colors.surfaceContainer,
                            contentColor = colors.onSurface,
                            borderWidth = 0.dp,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        ) {
                            Text(stringResource(R.string.snake_show_result))
                        }
                        GlassButton(
                            onClick = ::restartRun,
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            borderWidth = 0.dp,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        ) {
                            Text(stringResource(R.string.snake_restart))
                        }
                    }
                }
            } else if (!playing && !deathFreeze) {
                val fresh = world.elapsed == 0f
                val dead = !hero.alive
                SnakeDialog(
                    title = stringResource(
                        when {
                            dead -> R.string.snake_game_over_title
                            fresh -> R.string.snake_arena
                            else -> R.string.snake_paused_title
                        },
                    ),
                    primaryLabel = stringResource(
                        when {
                            dead -> R.string.snake_restart
                            fresh -> R.string.snake_start
                            else -> R.string.snake_resume
                        },
                    ),
                    primaryIcon = if (dead) Icons.Outlined.LineRestartAlt else Icons.Outlined.LinePlay,
                    onPrimary = {
                        if (dead) {
                            restartRun()
                        } else {
                            playing = true
                        }
                    },
                    onBack = component.onGoBack,
                    onSystemBack = { if (!fresh && hero.alive) playing = true else component.onGoBack() },
                    primaryContainerColor = if (dead) colors.errorContainer else colors.primaryContainer,
                    primaryContentColor = if (dead) colors.onErrorContainer else colors.onPrimaryContainer,
                    secondaryActions = {
                        if (dead) {
                            PrimaryButton(
                                text = stringResource(R.string.snake_review_board),
                                onClick = { reviewingDeath = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                                containerColor = colors.surfaceContainer,
                                contentColor = colors.onSurfaceVariant,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LineVisibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    },
                ) {
                    GameSwitch(true, component::switchGame)
                    Text(stringResource(R.string.snake_arena_hint))
                    Text(
                        text = stringResource(R.string.snake_keyboard_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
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
    BackHandler(playing || reviewingDeath || deathFreeze) {
        when {
            playing -> playing = false
            deathFreeze -> deathFreeze = false
            reviewingDeath -> reviewingDeath = false
        }
    }
}

@Composable
private fun stats(length: Int, score: Int) =
    stringResource(R.string.snake_length_label) + " " + length +
        "   ·   " + stringResource(R.string.snake_score_label) + " " + score

private class RadarColors(
    val player: Color,
    val predator: Color,
    val prey: Color,
    val prize: Color,
    val ring: Color,
)

@Composable
private fun ArenaRadar(
    world: Arena,
    frame: IntState,
    sizeDp: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val radarColors = remember(colors) {
        RadarColors(
            player = colors.primary,
            predator = colors.error,
            prey = colors.secondary,
            prize = colors.tertiary,
            ring = colors.onSurfaceVariant,
        )
    }
    val label = stringResource(R.string.snake_radar_label)
    GlassSurface(
        modifier = modifier
            .size(sizeDp)
            .semantics { contentDescription = label },
        style = GlassStyle.Thin,
        shape = CircleShape,
        color = colors.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            frame.intValue
            val radarRadius = size.minDimension * 0.44f
            val c = center
            val rangeWorld = 620f
            val scale = radarRadius / rangeWorld
            val strokeW = max(1.2f, size.minDimension * 0.016f)

            drawCircle(
                color = radarColors.ring,
                radius = radarRadius,
                center = c,
                alpha = 0.28f,
                style = Stroke(width = strokeW),
            )

            // 特殊道具光点（tertiary）
            for (d in world.drops) {
                if (d.prize == Prize.Food) continue
                val dx = (d.x - world.hero.x) * scale
                val dy = (d.y - world.hero.y) * scale
                if (dx * dx + dy * dy <= radarRadius * radarRadius) {
                    drawCircle(
                        color = radarColors.prize,
                        radius = size.minDimension * 0.024f,
                        center = Offset(c.x + dx, c.y + dy),
                    )
                }
            }

            // 大蛇（error，逼近雷达边缘的clamp到边缘预警）与小蛇（secondary）
            for (i in 1 until world.snakes.size) {
                val s = world.snakes[i]
                if (!s.alive) continue
                val dx = (s.x - world.hero.x) * scale
                val dy = (s.y - world.hero.y) * scale
                val dist = sqrt(dx * dx + dy * dy)
                val isLarger = s.length > world.hero.length
                if (isLarger) {
                    if (dist > radarRadius * 0.90f && dist > 0.01f) {
                        val clamp = radarRadius * 0.90f / dist
                        drawCircle(
                            color = radarColors.predator,
                            radius = size.minDimension * 0.032f,
                            center = Offset(c.x + dx * clamp, c.y + dy * clamp),
                        )
                    } else {
                        drawCircle(
                            color = radarColors.predator,
                            radius = size.minDimension * 0.034f,
                            center = Offset(c.x + dx, c.y + dy),
                        )
                    }
                } else if (dist <= radarRadius) {
                    drawCircle(
                        color = radarColors.prey,
                        radius = size.minDimension * 0.022f,
                        center = Offset(c.x + dx, c.y + dy),
                    )
                }
            }

            // 玩家中心点
            drawCircle(
                color = radarColors.player,
                radius = size.minDimension * 0.044f,
                center = c,
            )
        }
    }
}

private data class ArenaStats(
    val length: Int,
    val score: Int,
    val shield: Int,
    val magnet: Int,
    val bonus: Int,
    val reached: Boolean,
)

@Composable
private fun ArenaHud(world: Arena, frame: IntState, spacious: Boolean, modifier: Modifier) {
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
                .widthIn(min = if (spacious) 220.dp else 176.dp)
                .padding(
                    horizontal = if (spacious) 18.dp else 14.dp,
                    vertical = if (spacious) 12.dp else 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stats(status.length, status.score),
                style = if (spacious) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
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
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ArenaBoostButton(
    world: Arena,
    frame: IntState,
    sizeDp: Dp,
    modifier: Modifier,
) {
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
    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            modifier = modifier
                .size(sizeDp)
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
                if (active) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            color = colors.onPrimaryContainer,
                            radius = size.minDimension * 0.48f,
                            alpha = 0.32f,
                            style = Stroke(width = 2.4f),
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.LineFlashOn,
                    contentDescription = null,
                    tint = when {
                        !enabled -> colors.outline
                        active -> colors.onPrimaryContainer
                        else -> colors.onSurface
                    },
                    modifier = Modifier.size(if (sizeDp >= 64.dp) 30.dp else 26.dp),
                )
            }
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
    val gridDotFar = theme.onSurfaceVariant.copy(alpha = 0.075f)
    val joyRing = theme.onSurface.copy(alpha = 0.16f)
    val joyThumb = theme.primary.copy(alpha = 0.36f)
    val shadowColor = Color.Black.copy(alpha = 0.14f)
    val sheenColor = Color.White.copy(alpha = 0.16f)

    // 预计算每种蛇的皮肤（主体 / 描边 / 环纹 / 尾焰），绘制时零分配
    val heroSkin = SnakeSkin(theme.primary)
    val errorSkin = SnakeSkin(theme.error)
    val accentSkins = accents.map(::SnakeSkin)
    val rivalSkins = rivals.map(::SnakeSkin)

    // 蛇身屏幕坐标缓冲与复用路径（每帧逐条蛇重建，不分配新对象）
    var bodyPoints = FloatArray(1024)
    val bodyPath = Path()
    val sheenPath = Path()
    val shadowPath = Path()

    // 按量化体宽预缓存环纹虚线样式，避免每帧创建 FloatArray / PathEffect
    private val bandEffects = arrayOfNulls<PathEffect>(160)

    fun bandEffect(bodyR: Float): PathEffect {
        val idx = (bodyR * 2f).toInt().coerceIn(0, bandEffects.lastIndex)
        return bandEffects[idx] ?: run {
            val qR = idx * 0.5f
            PathEffect.dashPathEffect(
                floatArrayOf(qR * 1.05f, qR * 1.35f),
                qR * 1.6f,
            ).also { bandEffects[idx] = it }
        }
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

private class SnakeSkin(val fill: Color) {
    val outline = lerp(fill, Color.Black, .34f)
    val band = lerp(fill, Color.Black, .13f)
    val glow = fill.copy(alpha = .22f)
    val afterburnerCore = lerp(fill, Color.White, .45f).copy(alpha = .62f)
    val afterburnerHalo = fill.copy(alpha = .28f)
}

private fun DrawScope.paintArena(
    world: Arena,
    p: ArenaPalette,
    steer: HeadSteerState,
    steerRingRadiusPx: Float,
    reviewPan: Offset = Offset.Zero,
) {
    val h = world.hero
    val scale = size.minDimension / world.viewSpan
    val cx = center.x
    val cy = center.y
    val camX = h.x - reviewPan.x / scale
    val camY = h.y - reviewPan.y / scale

    fun pointX(x: Float) = cx + (x - camX) * scale
    fun pointY(y: Float) = cy + (y - camY) * scale
    fun visible(vx: Float, vy: Float, r: Float) =
        vx >= -r && vx <= size.width + r && vy >= -r && vy <= size.height + r

    // 1a. 远景视差微点星野（移动较慢的纵深层，营造悬浮速度感）
    val farStep = 128f
    val farParallax = 0.45f
    val fCamX = camX * farParallax
    val fCamY = camY * farParallax
    val farHalfW = size.width / (2f * scale) + farStep
    val farHalfH = size.height / (2f * scale) + farStep
    val farStartX = floor((fCamX - farHalfW) / farStep) * farStep
    val farEndX = fCamX + farHalfW
    val farStartY = floor((fCamY - farHalfH) / farStep) * farStep
    val farEndY = fCamY + farHalfH
    val farDotR = max(1.1f, 1.5f * scale)
    var fgy = farStartY
    while (fgy <= farEndY) {
        val fsy = cy + (fgy - fCamY) * scale
        var fgx = farStartX
        while (fgx <= farEndX) {
            drawCircle(p.gridDotFar, farDotR, Offset(cx + (fgx - fCamX) * scale, fsy))
            fgx += farStep
        }
        fgy += farStep
    }

    // 1b. 近景网格点阵：提供明确的速度与位移参照
    val gridStep = 80f
    val halfW = size.width / (2f * scale) + gridStep
    val halfH = size.height / (2f * scale) + gridStep
    val startX = floor((camX - halfW) / gridStep) * gridStep
    val endX = camX + halfW
    val startY = floor((camY - halfH) / gridStep) * gridStep
    val endY = camY + halfH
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

    // 2. 掉落物（普通光点 / 高价值击杀残骸 / 道具光晕环）
    val ringPhase = sin(world.elapsed * 4.5f) * 0.5f + 0.5f
    for (d in world.drops) {
        val vx = pointX(d.x)
        val vy = pointY(d.y)
        if (!visible(vx, vy, 24f * scale)) continue
        val at = Offset(vx, vy)
        val color = p.accents[d.prize.ordinal]
        when {
            d.prize != Prize.Food -> {
                val r = 12f * scale
                val ringR = r * (1.32f + 0.14f * ringPhase)
                drawCircle(color, r * (1.65f + 0.2f * ringPhase), at, alpha = .16f)
                drawCircle(color, ringR, at, alpha = .62f, style = Stroke(width = max(1.2f, 1.7f * scale)))
                drawCircle(color, r, at)
                drawPrizeBadge(at, r * 0.72f, d.prize, p)
            }
            d.value > 1 -> {
                val r = 5.6f * scale
                drawCircle(color, r * 2.2f, at, alpha = .18f)
                drawCircle(color, r * 1.62f, at, alpha = .55f, style = Stroke(width = max(1f, 1.3f * scale)))
                drawCircle(color, r, at)
            }
            else -> {
                drawCircle(color, 3.6f * scale, at)
            }
        }
    }

    // 3. 蛇体：接触投影 → 描边 → 主体 → 环纹 → 高光 → 加速尾焰
    for (index in world.snakes.indices.reversed()) {
        val s = world.snakes[index]
        // 玩家阵亡后仍保留绘制，方便在回看画面看清自己与击杀者的相对位置
        if (!s.alive && s !== h) continue
        val hx = pointX(s.x)
        val hy = pointY(s.y)
        val head = Offset(hx, hy)
        val r = s.radius * scale
        val skin = when {
            s === h -> p.heroSkin
            s.prize != Prize.Food -> p.accentSkins[s.prize.ordinal]
            s.length > h.length -> p.errorSkin
            else -> p.rivalSkins[index % p.rivalSkins.size]
        }
        val color = skin.fill
        val m = 2f * r
        if (pointX(s.maxX) < -m || pointX(s.minX) > size.width + m ||
            pointY(s.maxY) < -m || pointY(s.minY) > size.height + m
        ) continue
        if (s === h) drawCircle(color, 1.8f * r, head, alpha = .18f)
        drawSnakeBody(
            s = s,
            skin = skin,
            p = p,
            scale = scale,
            camX = camX,
            camY = camY,
            r = r,
            boosting = s === h && world.isBoosting,
        )

        if (!visible(hx, hy, 3f * r)) continue
        if (s === world.killer && !h.alive) {
            drawCircle(p.theme.error, 1.45f * r, head, alpha = .85f, style = Stroke(2.6f * scale))
        }
        if (s.shield > 0f) {
            drawCircle(p.accents[1], 1.42f * r, head, style = Stroke(2.2f * scale))
        }
        if (s === h) {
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
        drawCircle(Color.White, r * .42f, Offset(hx - r * .3f, hy - r * .36f), alpha = .2f)
        val dirX = cos(s.angle)
        val dirY = sin(s.angle)
        // 瞳孔看向目标方向：手指一动眼神先到，转向意图更直观
        val lookX = cos(s.target)
        val lookY = sin(s.target)
        for (side in -1..1 step 2) {
            val ex = hx + dirX * (.39f * r) - dirY * (.43f * r * side)
            val ey = hy + dirY * (.39f * r) + dirX * (.43f * r * side)
            drawCircle(Color.White, .31f * r, Offset(ex, ey))
            if (!s.alive) {
                val arm = .17f * r
                val sw = max(1.6f, .09f * r)
                drawLine(Color.Black, Offset(ex - arm, ey - arm), Offset(ex + arm, ey + arm), sw, StrokeCap.Round)
                drawLine(Color.Black, Offset(ex + arm, ey - arm), Offset(ex - arm, ey + arm), sw, StrokeCap.Round)
            } else {
                val pupil = Offset(ex + lookX * (.1f * r), ey + lookY * (.1f * r))
                drawCircle(Color.Black, .19f * r, pupil)
                drawCircle(Color.White, .065f * r, pupil - Offset(.05f * r, .06f * r))
            }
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

    // 3.5 被咬命中的精确接触点标记（阵亡定格与回看时展示）
    if (!h.alive && world.killer != null) {
        val ix = pointX(world.deathX)
        val iy = pointY(world.deathY)
        if (visible(ix, iy, 24f * scale)) {
            val impact = Offset(ix, iy)
            drawCircle(p.theme.error, 19f * scale, impact, alpha = .22f)
            drawCircle(p.theme.error, 13f * scale, impact, alpha = .9f, style = Stroke(2.4f * scale))
            drawCircle(p.theme.error, 3.6f * scale, impact)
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

    // 6. 浮动摇杆反馈：底座在按下点，拇指跟手指（超出半径时底座被拖着走）
    if (steer.active) {
        val base = steer.anchorInCanvas
        val thumb = steer.pointerInCanvas
        drawCircle(p.joyRing, steerRingRadiusPx, base, style = Stroke(width = 2.2f))
        drawCircle(p.joyThumb, steerRingRadiusPx * .42f, thumb)
    }
}

/**
 * 把蛇头与轨迹点（按 trailProgress 插值保证匀速流动）写入屏幕坐标缓冲，
 * 再用中点二次贝塞尔平滑成一条连续管状路径，取代逐节叠圆：
 * 边缘无“珠串”锯齿，绘制调用从数百次降到个位数。
 */
private fun DrawScope.drawSnakeBody(
    s: Swimmer,
    skin: SnakeSkin,
    p: ArenaPalette,
    scale: Float,
    camX: Float,
    camY: Float,
    r: Float,
    boosting: Boolean,
) {
    val count = s.segments // 点 0 = 蛇头，点 k = 第 k 节
    if (count <= 0) return
    if (p.bodyPoints.size < count * 2) p.bodyPoints = FloatArray(count * 4)
    val pts = p.bodyPoints
    val cx = center.x
    val cy = center.y
    val hx = cx + (s.x - camX) * scale
    val hy = cy + (s.y - camY) * scale
    pts[0] = hx
    pts[1] = hy
    val progress = s.trailProgress
    for (k in 1 until count) {
        val x = s.px(k)
        val y = s.py(k)
        pts[k * 2] = cx + (x + (s.px(k - 1) - x) * progress - camX) * scale
        pts[k * 2 + 1] = cy + (y + (s.py(k - 1) - y) * progress - camY) * scale
    }

    // 尾部最后若干节逐渐收细，其余部分为等宽管身
    val taper = min(9, count / 3)
    val bodyEnd = max(0, count - 1 - taper) // 管身路径覆盖点 [0, bodyEnd]
    val bodyR = s.radius * .95f * scale
    val outlineW = max(1.6f, bodyR * .16f)

    buildSmoothPath(p.bodyPath, pts, 0, bodyEnd)

    // 柔和偏移接触投影：让每条蛇悬浮在壁纸上方，呈现 2.5D 纵深感
    val shadowDx = 3.5f * scale
    val shadowDy = 5.5f * scale
    p.shadowPath.reset()
    p.shadowPath.addPath(p.bodyPath, Offset(shadowDx, shadowDy))
    drawTail(pts, bodyEnd, count, p.shadowColor, 0f, shadowDx, shadowDy) { s.bodyRadius(it) * scale }
    drawPath(p.shadowPath, p.shadowColor, style = Stroke(bodyR * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(p.shadowColor, r, Offset(hx + shadowDx, hy + shadowDy))

    // 加速光晕
    if (boosting) {
        drawPath(p.bodyPath, skin.glow, style = Stroke(bodyR * 2.3f + r * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    // 描边层：尾巴 + 管身 + 蛇头一起先画，填充层再整体覆盖，衔接处无缝
    drawTail(pts, bodyEnd, count, skin.outline, outlineW) { s.bodyRadius(it) * scale }
    drawPath(p.bodyPath, skin.outline, style = Stroke(bodyR * 2f + outlineW * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(skin.outline, r + outlineW, Offset(hx, hy))
    // 填充层
    drawTail(pts, bodyEnd, count, skin.fill, 0f) { s.bodyRadius(it) * scale }
    drawPath(p.bodyPath, skin.fill, style = Stroke(bodyR * 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // 环纹：虚线描边，相位锚定蛇头，花纹随身体一起游动（缓存 PathEffect 零分配）
    drawPath(
        p.bodyPath,
        skin.band,
        style = Stroke(
            width = bodyR * 1.7f,
            cap = StrokeCap.Butt,
            join = StrokeJoin.Round,
            pathEffect = p.bandEffect(bodyR),
        ),
    )
    // 高光：整体向左上偏移的细亮带，营造圆润立体感
    p.sheenPath.reset()
    p.sheenPath.addPath(p.bodyPath, Offset(-bodyR * .26f, -bodyR * .32f))
    drawPath(p.sheenPath, p.sheenColor, style = Stroke(bodyR * .34f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // 加速尾焰：尾部沿反方向喷射的分层光锥与火星
    if (boosting) {
        val tailIdx = count - 1
        val tx = pts[tailIdx * 2]
        val ty = pts[tailIdx * 2 + 1]
        var bx = tx - hx
        var by = ty - hy
        val bl = sqrt(bx * bx + by * by)
        if (bl < 0.5f) {
            bx = -cos(s.angle)
            by = -sin(s.angle)
        } else {
            bx /= bl
            by /= bl
        }
        val flicker = 0.78f + 0.22f * sin(progress * 2.6f)
        drawLine(
            color = skin.afterburnerHalo,
            start = Offset(tx, ty),
            end = Offset(tx + bx * bodyR * 3.6f * flicker, ty + by * bodyR * 3.6f * flicker),
            strokeWidth = bodyR * 1.35f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = skin.afterburnerCore,
            start = Offset(tx, ty),
            end = Offset(tx + bx * bodyR * 2.8f * flicker, ty + by * bodyR * 2.8f * flicker),
            strokeWidth = bodyR * 0.72f,
            cap = StrokeCap.Round,
        )
        drawCircle(skin.afterburnerCore, bodyR * 0.42f * flicker, Offset(tx + bx * bodyR * 1.9f * flicker, ty + by * bodyR * 1.9f * flicker))
    }
}

/** 尾巴：逐段圆头线段，线宽按节点半径递减，收尾平顺无波浪边。 */
private inline fun DrawScope.drawTail(
    pts: FloatArray,
    from: Int,
    count: Int,
    color: Color,
    extra: Float,
    dx: Float = 0f,
    dy: Float = 0f,
    radiusAt: (Int) -> Float,
) {
    for (k in from + 1 until count) {
        drawLine(
            color = color,
            start = Offset(pts[k * 2 - 2] + dx, pts[k * 2 - 1] + dy),
            end = Offset(pts[k * 2] + dx, pts[k * 2 + 1] + dy),
            strokeWidth = (radiusAt(k) + extra) * 2f,
            cap = StrokeCap.Round,
        )
    }
}

/** 中点二次贝塞尔平滑：经过首尾点，中间以采样点为控制点，折角处变成圆滑弧线。 */
private fun buildSmoothPath(path: Path, pts: FloatArray, from: Int, to: Int) {
    path.reset()
    path.moveTo(pts[from * 2], pts[from * 2 + 1])
    if (to <= from) {
        path.lineTo(pts[from * 2] + .01f, pts[from * 2 + 1])
        return
    }
    for (k in from + 1 until to) {
        val x = pts[k * 2]
        val y = pts[k * 2 + 1]
        path.quadraticTo(x, y, (x + pts[k * 2 + 2]) * .5f, (y + pts[k * 2 + 3]) * .5f)
    }
    path.lineTo(pts[to * 2], pts[to * 2 + 1])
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
