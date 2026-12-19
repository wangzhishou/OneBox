package com.wanbaohe.snake.screen

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.wanbaohe.snake.R
import com.wanbaohe.snake.component.SnakeComponent
import com.wanbaohe.snake.component.SnakePhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val BASE = "https://images.oneboxable.com/audio/survive30s"
private const val FOOD_SOUND_MIN_INTERVAL_MS = 95L

internal class SnakeSound(private val player: NetworkAudioPlayer, private val scope: CoroutineScope) {
    var muted = true
    var voice: TextToSpeech? = null
    var ready = false
    var announcement = ""
    private var lastFoodSoundMs = 0L

    fun play(name: String) {
        if (muted) return
        if (name == "near_miss") {
            val now = SystemClock.elapsedRealtime()
            if (now - lastFoodSoundMs < FOOD_SOUND_MIN_INTERVAL_MS) return
            lastFoodSoundMs = now
        }
        if (name == "win" && ready) voice?.speak(announcement, TextToSpeech.QUEUE_FLUSH, null, "goal")
        scope.launch { player.playEffect("$BASE/$name.ogg") }
    }
}

@Composable
internal fun rememberSound(component: SnakeComponent, playing: Boolean, muted: Boolean): SnakeSound {
    val scope = rememberCoroutineScope()
    val player = component.audio
    val sound = remember(player) { SnakeSound(player, scope) }
    val context = LocalContext.current
    sound.announcement = stringResource(R.string.snake_milestone_reached_short)
    sound.muted = muted
    DisposableEffect(sound) {
        onDispose {
            sound.voice?.shutdown()
            sound.voice = null
            sound.ready = false
            player.stopEffect()
            player.stopBackground()
        }
    }
    LaunchedEffect(muted) {
        if (!muted) {
            if (sound.voice == null) {
                sound.voice = TextToSpeech(context.applicationContext) { sound.ready = it == TextToSpeech.SUCCESS }
            }
            listOf("near_miss", "shield_gain", "game_over", "win", "phase_change").forEach {
                player.warmUp("$BASE/$it.ogg")
            }
        } else {
            player.stopEffect()
            player.stopBackground()
        }
    }
    LaunchedEffect(playing, muted) {
        if (playing && !muted) player.playBackground("$BASE/bgm.ogg") else player.stopBackground()
    }
    return sound
}

@Composable
internal fun ClassicAudio(component: SnakeComponent, phase: SnakePhase, muted: Boolean) {
    val sound = rememberSound(component, phase == SnakePhase.Playing, muted)
    LaunchedEffect(component) {
        var previous = component.uiState.value
        component.uiState.map { Triple(it.phase, it.foodsEaten, it.milestoneClaimedInRun) }
            .distinctUntilChanged().collect { (now, foods, goal) ->
                when {
                    goal && !previous.milestoneClaimedInRun -> sound.play("win")
                    now == SnakePhase.GameOver && previous.phase != now -> sound.play("game_over")
                    foods > previous.foodsEaten -> sound.play("near_miss")
                }
                previous = component.uiState.value
            }
    }
}
