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

package com.wanbaohe.decisionwheel.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 速度耦合线性马达触觉引擎：
 * - 高速过钉轻柔短促（防长时间震麻手）；
 * - 减速尾段最后数颗钉振幅逐步增强，放大“心跳悬念感”；
 * - 停稳揭晓时输出双击精工落锁触觉。
 */
internal class DecisionWheelHaptics(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }.getOrNull()

    fun tickForSpeed(angularSpeedRadSec: Float, manualDrag: Boolean = false) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val strength = if (manualDrag) {
            0.34f
        } else {
            val fast = ((angularSpeedRadSec - 1.5f) / 16f).coerceIn(0f, 1f)
            // Fast = 0.22 (light), slow suspense = 0.64 (rich tactile thump)
            (0.64f - fast * 0.42f).coerceIn(0.20f, 0.70f)
        }
        performPrimitive(vib, isClick = false, strength = strength)
    }

    fun settleConfirm() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val supported = vib.arePrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_TICK,
            )
            if (supported.size == 2 && supported[0] && supported[1]) {
                runCatching {
                    vib.vibrate(
                        VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f)
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.46f, 48)
                            .compose()
                    )
                }
                return
            }
        }
        runCatching {
            vib.vibrate(VibrationEffect.createOneShot(24L, 180))
        }
    }

    fun hubClick() {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        performPrimitive(vib, isClick = true, strength = 0.55f)
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }

    private fun performPrimitive(vib: Vibrator, isClick: Boolean, strength: Float) {
        val amount = strength.coerceIn(0.08f, 1f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val primitive = if (isClick) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            } else {
                VibrationEffect.Composition.PRIMITIVE_TICK
            }
            if (vib.arePrimitivesSupported(primitive).firstOrNull() == true) {
                runCatching {
                    vib.vibrate(
                        VibrationEffect.startComposition()
                            .addPrimitive(primitive, amount)
                            .compose()
                    )
                }
                return
            }
        }
        val amp = (amount * 220f).toInt().coerceIn(20, 255)
        runCatching {
            vib.vibrate(VibrationEffect.createOneShot(10L + (amount * 12f).toLong(), amp))
        }
    }
}
