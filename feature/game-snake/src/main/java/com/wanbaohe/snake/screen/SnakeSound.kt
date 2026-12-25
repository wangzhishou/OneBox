package com.wanbaohe.snake.screen

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.wanbaohe.common.game.GameSoundCue
import com.wanbaohe.common.game.ProceduralGameAudio
import com.wanbaohe.common.game.rememberProceduralGameAudio

private const val FOOD_SOUND_MIN_INTERVAL_MS = 95L
private const val COMBO_WINDOW_MS = 2200L

internal class SnakeSound(private val audio: ProceduralGameAudio) {
    var muted = true
    private var lastFoodSoundMs = 0L
    private var streakCombo = 1

    fun playPellet(combo: Int = 0, pan: Float = 0f) {
        if (muted) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastFoodSoundMs < FOOD_SOUND_MIN_INTERVAL_MS) return
        streakCombo = if (combo > 0) {
            combo.coerceAtMost(12)
        } else if (now - lastFoodSoundMs <= COMBO_WINDOW_MS) {
            (streakCombo + 1).coerceAtMost(12)
        } else {
            1
        }
        lastFoodSoundMs = now
        audio.play(GameSoundCue.Pellet(combo = streakCombo, pan = pan.coerceIn(-0.85f, 0.85f)))
    }

    fun play(cue: GameSoundCue) {
        if (muted) return
        audio.play(cue)
    }
}

@Composable
internal fun rememberSound(muted: Boolean): SnakeSound {
    val audio = rememberProceduralGameAudio(enabled = !muted, ambientBgmEnabled = false)
    val sound = remember(audio) { SnakeSound(audio) }
    sound.muted = muted
    return sound
}
