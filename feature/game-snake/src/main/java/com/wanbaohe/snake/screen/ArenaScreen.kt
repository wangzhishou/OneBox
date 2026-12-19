package com.wanbaohe.snake.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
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
                color = if (active) colors.primary else colors.surfaceContainer,
                contentColor = if (active) colors.onPrimary else colors.onSurface,
                contentPadding = PaddingValues(6.dp),
            ) { Text(stringResource(if (arena) R.string.snake_arena else R.string.snake_classic_game)) }
        }
    }
}

@Composable
internal fun ArenaScreen(component: SnakeComponent) {
    var world by remember { mutableStateOf(component.arena) }
    val hero = world.hero
    var playing by remember { mutableStateOf(false) }
    val muted by remember(component) { component.uiState.map { it.soundMuted }.distinctUntilChanged() }
        .collectAsState(component.uiState.value.soundMuted)
    val sound = rememberSound(component, playing, muted)
    val frame = remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) playing = false }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(world, playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (hero.alive) {
            val now = withFrameNanos { it }
            var dt = ((now-last)/1e9f).coerceIn(0f, .06f)
            last = now
            val length = hero.length
            val powers = hero.shield + hero.bonus + hero.magnet
            while (dt>0 && hero.alive) {
                val step = min(dt, .016f)
                world.tick(step)
                dt -= step
            }
            when {
                !world.reached && hero.length >= world.goal -> {
                    component.checkGoal()
                    sound.play("win")
                }
                !hero.alive -> sound.play("game_over")
                hero.shield + hero.bonus + hero.magnet > powers -> sound.play("shield_gain")
                hero.length > length -> sound.play(if (hero.length-length>2) "phase_change" else "near_miss")
            }
            frame.intValue++
        }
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
                Icon(Icons.Outlined.LineMusicNote, stringResource(if (muted) R.string.snake_sound_off else R.string.snake_sound_on),
                    tint = if (muted) colors.outline else colors.primary)
            }
            GlassIconButton(onClick = { playing = false }) {
                Icon(Icons.Outlined.LinePauseBars, stringResource(R.string.snake_pause))
            }
        },
        background = {
            Canvas(Modifier.fillMaxSize()) {
                frame.intValue
                paintArena(world, palette)
            }
        },
        content = {
            if (playing) {
                Box(Modifier.fillMaxSize().pointerInput(world) {
                    detectDragGestures { change, delta ->
                        change.consume()
                        if (delta.getDistanceSquared() > .1f) hero.target = atan2(delta.y, delta.x)
                    }
                }.pointerInput(world) {
                    detectTapGestures(onDoubleTap = {
                        if (hero.length > 5 && world.boost == 0f) {
                            hero.length--
                            world.boost = 1.5f
                        }
                    })
                })
            }
        },
        foreground = {
            if (playing) {
                ArenaHud(world, frame, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
            } else {
                val fresh = world.elapsed == 0f
                SnakeDialog(
                    title = stringResource(when {
                        !hero.alive -> R.string.snake_game_over_title
                        fresh -> R.string.snake_arena
                        else -> R.string.snake_paused_title
                    }),
                    primaryLabel = stringResource(when {
                        !hero.alive -> R.string.snake_restart
                        fresh -> R.string.snake_start
                        else -> R.string.snake_resume
                    }),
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
                    if (!fresh) Text(stats(world))
                    Text(stringResource(R.string.snake_best_value, component.arenaBest))
                    if (world.reached) Text(stringResource(R.string.snake_milestone_reached_short))
                    else if (world.points > 0) Text(stringResource(R.string.snake_milestone_reward_hint, world.goal, world.points))
                }
            }
        }
    )
    BackHandler(playing) { playing = false }
}

@Composable
private fun stats(world: Arena) = stringResource(R.string.snake_length_label) + " " + world.hero.length +
    "   ·   " + stringResource(R.string.snake_score_label) + " " + world.score

private data class ArenaStats(val length: Int, val score: Int, val shield: Int, val magnet: Int, val bonus: Int)

@Composable
private fun ArenaHud(world: Arena, frame: IntState, modifier: Modifier) {
    val status by remember(world) {
        derivedStateOf {
            frame.intValue
            val h = world.hero
            ArenaStats(h.length, world.score, ceil(h.shield).toInt(), ceil(h.magnet).toInt(), ceil(h.bonus).toInt())
        }
    }
    GlassSurface(modifier = modifier) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stats(world))
            val powers = buildString {
                if (status.shield>0) append(" 🛡 ${status.shield}")
                if (status.magnet>0) append(" 🧲 ${status.magnet}")
                if (status.bonus>0) append(" ×2 ${status.bonus}")
            }
            Text((if (world.reached) stringResource(R.string.snake_milestone_reached_short)
                else stringResource(R.string.snake_milestone_short, status.length, world.goal)) + powers,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

private class ArenaPalette(val theme: ColorScheme) {
    private val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(theme.primary.toArgb(), it) }
    private fun tone(angle: Float) = Color.hsv((hsv[0]+angle)%360, hsv[1].coerceIn(.52f,.88f), hsv[2].coerceIn(.66f,.96f))
    val accents = listOf(theme.primary, tone(55f), tone(180f), tone(290f))
    val rivals = listOf(tone(125f), tone(215f), tone(330f), theme.tertiary)
    val glyphs = listOf("", "🛡", "🧲", "×2")
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        color = theme.onSurface.toArgb()
    }
}

private fun DrawScope.paintArena(world: Arena, p: ArenaPalette) {
    val h = world.hero
    val scale = size.minDimension / (420f + min(260f, sqrt(h.length.toFloat()) * 9))
    fun point(x: Float, y: Float) = Offset(center.x + (x-h.x)*scale, center.y + (y-h.y)*scale)
    fun visible(v: Offset, r: Float) =
        v.x >= -r && v.x <= size.width+r && v.y >= -r && v.y <= size.height+r
    fun badge(at: Offset, prize: Prize) {
        if (prize == Prize.Food) return
        p.paint.textSize = 17*scale
        drawContext.canvas.nativeCanvas.drawText(p.glyphs[prize.ordinal], at.x, at.y+6*scale, p.paint)
    }
    for (d in world.drops) {
        val at = point(d.x,d.y)
        if (!visible(at, 16*scale)) continue
        val color = p.accents[d.prize.ordinal]
        val r = scale * if (d.prize == Prize.Food) 3.6f else 12f
        if (d.prize != Prize.Food) drawCircle(color, r*1.4f, at, alpha=.15f)
        drawCircle(color, r, at)
        badge(at,d.prize)
    }
    for (index in world.snakes.indices.reversed()) {
        val s = world.snakes[index]
        if (!s.alive) continue
        val head = point(s.x,s.y)
        val r = s.radius*scale
        val color = when {
            s === h -> p.theme.primary
            s.prize != Prize.Food -> p.accents[s.prize.ordinal]
            s.length > h.length -> p.theme.error
            else -> p.rivals[index%p.rivals.size]
        }
        // 轨迹每节最多 6 个单位。整块都在屏外时跳过后续 31 节。
        var i = s.segments
        while (i > 0) {
            i--
            val at = point(s.px(i),s.py(i))
            if (!visible(at,r)) {
                if (i >= 31 && !visible(at, r + 32*6*scale)) i -= 31
                continue
            }
            val radius = s.bodyRadius(i) * scale
            drawCircle(lerp(color,p.theme.surface,.13f + .12f*sin(i*.35f)),radius,at)
        }
        if (!visible(head,3*r)) continue
        if (s.shield>0) drawCircle(p.accents[1],1.4f*r,head,style=Stroke(2*scale))
        if (s === h) drawCircle(color,1.8f*r,head,alpha=.18f)
        drawCircle(color,r,head)
        val dir = Offset(cos(s.angle),sin(s.angle))
        for (side in -1..1 step 2) {
            val eye = head + dir*(.39f*r) + Offset(-dir.y,dir.x)*(.43f*r*side)
            drawCircle(Color.White,.31f*r,eye)
            drawCircle(Color.Black,.16f*r,eye+dir*(.11f*r))
        }
        badge(head-Offset(0f,2*r),s.prize)
    }
}
