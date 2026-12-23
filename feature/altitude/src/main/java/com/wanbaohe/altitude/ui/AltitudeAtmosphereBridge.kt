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

package com.wanbaohe.altitude.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.altitude.component.AltitudeUiState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos

internal object AltitudeAtmosphereProtocol {
    const val CMD_SET_ATMOSPHERE = 256
    const val CMD_SET_THEME = 257
    const val CMD_SET_INTERACTION = 258

    fun encodeAtmosphere(state: AltitudeUiState): ByteArray {
        val altitude = (state.currentAltitudeMeters ?: 50f).coerceIn(-500f, 10000f)
        val weather = state.weatherInfo
        val iconCode = weather?.icon?.toIntOrNull() ?: 100
        val weatherType = mapWeatherType(iconCode)
        val sunElevation = computeSunElevation(state.cityInfo?.tz)
        val cloudCover = (weather?.cloud?.toFloatOrNull()?.div(100f))
            ?: defaultCloudCover(weatherType)
        val windSpeed = ((weather?.windSpeed?.toFloatOrNull() ?: 8f) / 55f).coerceIn(0f, 1f)
        val windDirRad = parseWindDirRad(weather?.windDir.orEmpty())
        val humidity = ((weather?.humidity?.toFloatOrNull() ?: 50f) / 100f).coerceIn(0f, 1f)

        return ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(altitude)
            .putFloat(sunElevation)
            .putFloat(cloudCover.coerceIn(0f, 1f))
            .putFloat(windSpeed)
            .putFloat(windDirRad)
            .putFloat(humidity)
            .putInt(weatherType)
            .array()
    }

    fun encodeTheme(colorScheme: ColorScheme): ByteArray {
        val isDark = if (colorScheme.background.luminance() < 0.5f) 1f else 0f
        fun ByteBuffer.putRgb(c: Color): ByteBuffer = putFloat(c.red).putFloat(c.green).putFloat(c.blue)
        return ByteBuffer.allocate(52).order(ByteOrder.LITTLE_ENDIAN)
            .putRgb(colorScheme.primary)
            .putRgb(colorScheme.secondary)
            .putRgb(colorScheme.tertiary)
            .putRgb(colorScheme.surface)
            .putFloat(isDark)
            .array()
    }

    fun encodeInteraction(
        tiltX: Float,
        tiltY: Float,
        scrollProgress: Float,
        heroCenterX: Float = 0.5f,
        heroCenterY: Float = 0.77f,
        heroRadius: Float = 0.12f,
    ): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(tiltX.coerceIn(-1f, 1f))
            .putFloat(tiltY.coerceIn(-1f, 1f))
            .putFloat(scrollProgress.coerceIn(0f, 1f))
            .putFloat(heroCenterX)
            .putFloat(heroCenterY)
            .putFloat(heroRadius.coerceIn(0.02f, 0.6f))
            .array()

    // 0=Clear, 1=Cloudy, 2=Overcast/Fog, 3=Rain, 4=Thunder, 5=Snow
    private fun mapWeatherType(code: Int): Int = when {
        code == 302 || code == 303 || code == 304 -> 4
        code in 300..399 -> 3
        code in 400..499 -> 5
        code == 104 || code in 500..599 -> 2
        code in 101..103 || code in 151..153 -> 1
        else -> 0
    }

    private fun defaultCloudCover(weatherType: Int): Float = when (weatherType) {
        0 -> 0.14f
        1 -> 0.48f
        2 -> 0.86f
        3 -> 0.82f
        4 -> 0.92f
        5 -> 0.78f
        else -> 0.25f
    }

    private fun computeSunElevation(tzId: String?): Float {
        val tz = tzId?.takeIf { it.isNotBlank() }?.let { runCatching { TimeZone.getTimeZone(it) }.getOrNull() }
            ?: TimeZone.getDefault()
        val cal = Calendar.getInstance(tz)
        val hour = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
        // Cosine solar curve: solar noon (~12:30) -> +1.0, midnight (~00:30) -> -1.0
        return (-cos((hour - 0.5f) / 24f * 2f * PI)).toFloat().coerceIn(-1f, 1f)
    }

    private fun parseWindDirRad(dir: String): Float {
        val lower = dir.lowercase()
        val deg = when {
            "东北" in dir || lower == "ne" -> 45f
            "东南" in dir || lower == "se" -> 135f
            "西南" in dir || lower == "sw" -> 225f
            "西北" in dir || lower == "nw" -> 315f
            "东" in dir || lower == "e" -> 90f
            "南" in dir || lower == "s" -> 180f
            "西" in dir || lower == "w" -> 270f
            else -> 0f
        }
        return (deg * PI / 180.0).toFloat()
    }
}
