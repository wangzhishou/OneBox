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

package com.wanbaohe.noisemeter.ui

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBuild
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmojiTransportation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEnergyLeaf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.wanbaohe.noisemeter.domain.NoiseLevelBand
import com.wanbaohe.noisemeter.domain.NoiseScenePreset
import java.util.Locale
import com.shifenmiao.core.R as CoreR

@Immutable
internal data class NoiseBandVisual(
    val containerColor: Color,
    val contentColor: Color,
    val accentColor: Color,
)

/**
 * 严格遵循 Material3 Container 色系，按声压级平滑过渡色阶：
 * - 极静/安静：tertiaryContainer / primaryContainer（舒缓清爽）
 * - 适中：primaryContainer（稳重清晰）
 * - 偏吵：secondaryContainer 与 errorContainer 柔合（轻提示）
 * - 高噪/伤害：errorContainer（醒目警示，开/关玻璃与浅深色均清晰可读）
 */
@Composable
internal fun NoiseLevelBand.visualColors(
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
): NoiseBandVisual = when (this) {
    NoiseLevelBand.WHISPER -> NoiseBandVisual(
        containerColor = colorScheme.tertiaryContainer,
        contentColor = colorScheme.onTertiaryContainer,
        accentColor = colorScheme.tertiary,
    )
    NoiseLevelBand.QUIET -> NoiseBandVisual(
        containerColor = lerp(colorScheme.tertiaryContainer, colorScheme.primaryContainer, 0.45f),
        contentColor = colorScheme.onPrimaryContainer,
        accentColor = lerp(colorScheme.tertiary, colorScheme.primary, 0.45f),
    )
    NoiseLevelBand.MODERATE -> NoiseBandVisual(
        containerColor = colorScheme.primaryContainer,
        contentColor = colorScheme.onPrimaryContainer,
        accentColor = colorScheme.primary,
    )
    NoiseLevelBand.NOISY -> NoiseBandVisual(
        containerColor = lerp(colorScheme.secondaryContainer, colorScheme.errorContainer, 0.35f),
        contentColor = colorScheme.onSecondaryContainer,
        accentColor = lerp(colorScheme.secondary, colorScheme.error, 0.42f),
    )
    NoiseLevelBand.HIGH_RISK -> NoiseBandVisual(
        containerColor = colorScheme.errorContainer,
        contentColor = colorScheme.onErrorContainer,
        accentColor = lerp(colorScheme.error, colorScheme.tertiary, 0.18f),
    )
    NoiseLevelBand.EXTREME -> NoiseBandVisual(
        containerColor = colorScheme.errorContainer,
        contentColor = colorScheme.onErrorContainer,
        accentColor = colorScheme.error,
    )
}

@StringRes
internal fun NoiseLevelBand.statusLabelRes(): Int = when (this) {
    NoiseLevelBand.WHISPER -> CoreR.string.noise_meter_band_whisper_status
    NoiseLevelBand.QUIET -> CoreR.string.noise_meter_band_quiet_status
    NoiseLevelBand.MODERATE -> CoreR.string.noise_meter_band_moderate_status
    NoiseLevelBand.NOISY -> CoreR.string.noise_meter_band_noisy_status
    NoiseLevelBand.HIGH_RISK -> CoreR.string.noise_meter_band_high_risk_status
    NoiseLevelBand.EXTREME -> CoreR.string.noise_meter_band_extreme_status
}

@StringRes
internal fun NoiseLevelBand.titleRes(): Int = when (this) {
    NoiseLevelBand.WHISPER -> CoreR.string.noise_meter_band_whisper_title
    NoiseLevelBand.QUIET -> CoreR.string.noise_meter_band_quiet_title
    NoiseLevelBand.MODERATE -> CoreR.string.noise_meter_band_moderate_title
    NoiseLevelBand.NOISY -> CoreR.string.noise_meter_band_noisy_title
    NoiseLevelBand.HIGH_RISK -> CoreR.string.noise_meter_band_high_risk_title
    NoiseLevelBand.EXTREME -> CoreR.string.noise_meter_band_extreme_title
}

@StringRes
internal fun NoiseLevelBand.descRes(): Int = when (this) {
    NoiseLevelBand.WHISPER -> CoreR.string.noise_meter_band_whisper_desc
    NoiseLevelBand.QUIET -> CoreR.string.noise_meter_band_quiet_desc
    NoiseLevelBand.MODERATE -> CoreR.string.noise_meter_band_moderate_desc
    NoiseLevelBand.NOISY -> CoreR.string.noise_meter_band_noisy_desc
    NoiseLevelBand.HIGH_RISK -> CoreR.string.noise_meter_band_high_risk_desc
    NoiseLevelBand.EXTREME -> CoreR.string.noise_meter_band_extreme_desc
}

internal fun NoiseLevelBand.icon(): ImageVector = when (this) {
    NoiseLevelBand.WHISPER -> Icons.Outlined.LineEnergyLeaf
    NoiseLevelBand.QUIET -> Icons.Outlined.LineBook
    NoiseLevelBand.MODERATE -> Icons.Outlined.LineGroup
    NoiseLevelBand.NOISY -> Icons.Outlined.LineEmojiTransportation
    NoiseLevelBand.HIGH_RISK -> Icons.Outlined.LineBuild
    NoiseLevelBand.EXTREME -> Icons.Outlined.LineFlight
}

@StringRes
internal fun NoiseScenePreset.labelRes(): Int = when (this) {
    NoiseScenePreset.BEDROOM -> CoreR.string.noise_meter_scene_bedroom
    NoiseScenePreset.OFFICE -> CoreR.string.noise_meter_scene_office
    NoiseScenePreset.HOUSE_VIEWING -> CoreR.string.noise_meter_scene_house_viewing
    NoiseScenePreset.RENOVATION -> CoreR.string.noise_meter_scene_renovation
    NoiseScenePreset.TRAFFIC -> CoreR.string.noise_meter_scene_traffic
    NoiseScenePreset.CAFE -> CoreR.string.noise_meter_scene_cafe
}

internal fun formatDurationMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

internal fun formatDbOneDecimal(db: Float?): String {
    if (db == null || !db.isFinite()) return "--"
    return String.format(Locale.US, "%.1f", db.coerceIn(0f, 120f))
}

internal fun formatDbInt(db: Float?): String {
    if (db == null || !db.isFinite()) return "--"
    return String.format(Locale.US, "%.0f", db.coerceIn(0f, 120f))
}
