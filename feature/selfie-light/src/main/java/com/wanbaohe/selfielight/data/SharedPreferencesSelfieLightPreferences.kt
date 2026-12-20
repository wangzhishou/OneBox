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

package com.wanbaohe.selfielight.data

import android.content.Context
import androidx.core.content.edit
import com.wanbaohe.selfielight.domain.SelfieLightPreferences
import com.wanbaohe.selfielight.domain.SelfieLightSavedState
import com.wanbaohe.selfielight.domain.SelfieLightSettings
import com.wanbaohe.selfielight.domain.SelfieLightTimer
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SharedPreferencesSelfieLightPreferences @Inject constructor(
    @ApplicationContext context: Context,
) : SelfieLightPreferences {

    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun load(): SelfieLightSavedState = runCatching {
        val raw = preferences.getString(KEY_STATE, null) ?: return SelfieLightSavedState()
        decode(JSONObject(raw))
    }.getOrDefault(SelfieLightSavedState())

    override suspend fun save(state: SelfieLightSavedState) {
        preferences.edit {
            putString(KEY_STATE, encode(state))
        }
    }

    private fun encode(saved: SelfieLightSavedState): String {
        val settings = saved.settings
        return JSONObject().apply {
            put("hue", settings.hue.toDouble())
            put("softness", settings.softness.toDouble())
            put("brightness", settings.brightness.toDouble())
            put("timer", settings.timer.name)
            put("mirrorEnabled", settings.mirrorEnabled)
            put("pureLightMode", settings.pureLightMode)
            put("controlsExpanded", settings.controlsExpanded)
            put("lastCaptureUri", saved.lastCaptureUri)
        }.toString()
    }

    private fun decode(json: JSONObject): SelfieLightSavedState {
        val defaults = SelfieLightSettings()
        val hue = json.optDouble("hue", defaults.hue.toDouble())
            .toFloat()
            .takeIf(Float::isFinite)
            ?.coerceIn(0f, 360f)
            ?: defaults.hue
        val softness = json.optDouble("softness", defaults.softness.toDouble())
            .toFloat()
            .takeIf(Float::isFinite)
            ?.coerceIn(0f, 1f)
            ?: defaults.softness
        val brightness = json.optDouble("brightness", defaults.brightness.toDouble())
            .toFloat()
            .takeIf(Float::isFinite)
            ?.coerceIn(0.15f, 1f)
            ?: defaults.brightness
        val timer = runCatching {
            SelfieLightTimer.valueOf(json.optString("timer", defaults.timer.name))
        }.getOrDefault(defaults.timer)

        return SelfieLightSavedState(
            settings = SelfieLightSettings(
                hue = hue,
                softness = softness,
                brightness = brightness,
                timer = timer,
                mirrorEnabled = json.optBoolean("mirrorEnabled", defaults.mirrorEnabled),
                pureLightMode = json.optBoolean("pureLightMode", defaults.pureLightMode),
                controlsExpanded = json.optBoolean("controlsExpanded", defaults.controlsExpanded),
            ),
            lastCaptureUri = json.optString("lastCaptureUri", ""),
        )
    }

    private companion object {
        const val PREFS_NAME = "selfie_light_preferences"
        const val KEY_STATE = "saved_state"
    }
}
