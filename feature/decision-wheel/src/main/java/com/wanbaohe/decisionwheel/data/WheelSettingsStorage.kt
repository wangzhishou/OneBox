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

package com.wanbaohe.decisionwheel.data

import com.tencent.mmkv.MMKV
import com.wanbaohe.decisionwheel.component.WheelSettings
import com.wanbaohe.decisionwheel.component.WheelViewMode

/**
 * 转盘设置与上次使用转盘的轻量持久化（MMKV）。
 */
object WheelSettingsStorage {

    private const val KEY_DURATION = "spin_duration_millis"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_REMOVE_ON_SPIN = "remove_on_spin"
    private const val KEY_VIEW_MODE = "view_mode"
    private const val KEY_LAST_WHEEL_ID = "last_wheel_id"

    private val mmkv: MMKV get() = MMKV.mmkvWithID("decision_wheel")

    fun load(): WheelSettings {
        val rawMode = mmkv.decodeString(KEY_VIEW_MODE, WheelViewMode.MODE_2_5D.name)
        val viewMode = WheelViewMode.entries.firstOrNull { it.name == rawMode }
            ?: WheelViewMode.MODE_2_5D
        return WheelSettings(
            spinDurationMillis = mmkv.decodeInt(KEY_DURATION, 4000).coerceIn(1500, 8000),
            soundEnabled = mmkv.decodeBool(KEY_SOUND, true),
            hapticsEnabled = mmkv.decodeBool(KEY_HAPTICS, true),
            removeOnSpin = mmkv.decodeBool(KEY_REMOVE_ON_SPIN, false),
            viewMode = viewMode,
        )
    }

    fun save(settings: WheelSettings) {
        mmkv.encode(KEY_DURATION, settings.spinDurationMillis.coerceIn(1500, 8000))
        mmkv.encode(KEY_SOUND, settings.soundEnabled)
        mmkv.encode(KEY_HAPTICS, settings.hapticsEnabled)
        mmkv.encode(KEY_REMOVE_ON_SPIN, settings.removeOnSpin)
        mmkv.encode(KEY_VIEW_MODE, settings.viewMode.name)
    }

    fun loadLastWheelId(): String? = mmkv.decodeString(KEY_LAST_WHEEL_ID, null)?.takeIf { it.isNotBlank() }

    fun saveLastWheelId(wheelId: String?) {
        if (wheelId.isNullOrBlank()) {
            mmkv.removeValueForKey(KEY_LAST_WHEEL_ID)
        } else {
            mmkv.encode(KEY_LAST_WHEEL_ID, wheelId)
        }
    }
}
