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

package com.wanbaohe.piano.audio

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Velocity-aware mechanical keybed haptic driver.
 *
 * Maps strike velocity to Android R+ PRIMITIVE_TICK / PRIMITIVE_CLICK amplitudes with
 * gentle glissando throttling so rapid slides feel crisp without buzzing.
 */
internal class PianoHaptics(context: Context) {
    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }.getOrNull()

    private val supportsTick: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            (vibrator?.arePrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)?.firstOrNull() == true)

    private val supportsClick: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            (vibrator?.arePrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)?.firstOrNull() == true)

    private var lastTriggerMs = 0L

    fun onKeyStrike(velocity: Float, isSlide: Boolean) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val now = SystemClock.elapsedRealtime()
        if (isSlide && now - lastTriggerMs < 24L) return
        lastTriggerMs = now

        val scaled = (velocity.coerceIn(0.20f, 1.0f) * if (isSlide) 0.42f else 0.78f).coerceIn(0.10f, 0.92f)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val primitive = when {
                    !isSlide && scaled >= 0.58f && supportsClick -> VibrationEffect.Composition.PRIMITIVE_CLICK
                    supportsTick -> VibrationEffect.Composition.PRIMITIVE_TICK
                    supportsClick -> VibrationEffect.Composition.PRIMITIVE_CLICK
                    else -> -1
                }
                if (primitive >= 0) {
                    vib.vibrate(
                        VibrationEffect.startComposition()
                            .addPrimitive(primitive, scaled)
                            .compose()
                    )
                    return
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = (scaled * 180f).toInt().coerceIn(18, 220)
                val durMs = if (isSlide) 7L else 11L
                vib.vibrate(VibrationEffect.createOneShot(durMs, amp))
            }
        } catch (_: Throwable) {
            // Ignore restricted device vibrator failures
        }
    }

    fun cancel() {
        try {
            vibrator?.cancel()
        } catch (_: Throwable) {
            // Ignore
        }
    }
}
