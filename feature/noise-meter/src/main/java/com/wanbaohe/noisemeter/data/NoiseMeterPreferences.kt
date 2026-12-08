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

package com.wanbaohe.noisemeter.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.wanbaohe.noisemeter.domain.NoiseMeterSettings
import com.wanbaohe.noisemeter.domain.NoiseResponseMode
import com.wanbaohe.noisemeter.domain.NoiseWeightingMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 噪音检测设置项持久化（校准偏移、计权模式、响应速度、预警阈值、屏幕常亮）。
 */
@Singleton
class NoiseMeterPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(readSettings())
    val settingsFlow: StateFlow<NoiseMeterSettings> = _settingsFlow.asStateFlow()

    fun update(transform: (NoiseMeterSettings) -> NoiseMeterSettings) {
        val next = sanitize(transform(_settingsFlow.value))
        _settingsFlow.value = next
        prefs.edit {
            putFloat(KEY_CALIBRATION_DB, next.calibrationOffsetDb)
            putString(KEY_WEIGHTING, next.weightingMode.name)
            putString(KEY_RESPONSE, next.responseMode.name)
            putFloat(KEY_THRESHOLD_DB, next.alertThresholdDb)
            putBoolean(KEY_VIBRATE_ON_EXCEED, next.vibrateOnExceed)
            putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOn)
        }
    }

    private fun readSettings(): NoiseMeterSettings {
        return sanitize(
            NoiseMeterSettings(
                calibrationOffsetDb = prefs.getFloat(KEY_CALIBRATION_DB, 0f),
                weightingMode = NoiseWeightingMode.fromStored(
                    prefs.getString(KEY_WEIGHTING, NoiseWeightingMode.A_WEIGHTED.name).orEmpty()
                ),
                responseMode = NoiseResponseMode.fromStored(
                    prefs.getString(KEY_RESPONSE, NoiseResponseMode.FAST.name).orEmpty()
                ),
                alertThresholdDb = prefs.getFloat(
                    KEY_THRESHOLD_DB,
                    NoiseMeterSettings.DEFAULT_ALERT_THRESHOLD_DB,
                ),
                vibrateOnExceed = prefs.getBoolean(KEY_VIBRATE_ON_EXCEED, true),
                keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            )
        )
    }

    private fun sanitize(settings: NoiseMeterSettings): NoiseMeterSettings {
        val calibration = ((settings.calibrationOffsetDb * 2f).roundToInt() / 2f)
            .coerceIn(NoiseMeterSettings.MIN_CALIBRATION_DB, NoiseMeterSettings.MAX_CALIBRATION_DB)
        val threshold = settings.alertThresholdDb.roundToInt().toFloat()
            .coerceIn(NoiseMeterSettings.MIN_THRESHOLD_DB, NoiseMeterSettings.MAX_THRESHOLD_DB)
        return settings.copy(
            calibrationOffsetDb = calibration,
            alertThresholdDb = threshold,
        )
    }

    private companion object {
        const val PREFS_NAME = "onebox_noise_meter_prefs"
        const val KEY_CALIBRATION_DB = "calibration_offset_db"
        const val KEY_WEIGHTING = "weighting_mode"
        const val KEY_RESPONSE = "response_mode"
        const val KEY_THRESHOLD_DB = "alert_threshold_db"
        const val KEY_VIBRATE_ON_EXCEED = "vibrate_on_exceed"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    }
}
