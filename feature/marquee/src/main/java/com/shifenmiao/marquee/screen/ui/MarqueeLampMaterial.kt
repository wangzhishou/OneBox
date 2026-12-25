/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.marquee.screen.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatPaint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSelfieLight
import androidx.compose.ui.graphics.vector.ImageVector

internal enum class MarqueeLampMaterial {
    NEON,
    LED_MATRIX,
    EDITORIAL,
}

@Composable
internal fun MarqueeLampMaterial.label(): String = when (this) {
    MarqueeLampMaterial.NEON -> stringResource(ResR.string.ui_marquee_material_neon)
    MarqueeLampMaterial.LED_MATRIX -> stringResource(ResR.string.ui_marquee_material_led)
    MarqueeLampMaterial.EDITORIAL -> stringResource(ResR.string.ui_marquee_material_editorial)
}

internal val MarqueeLampMaterial.icon: ImageVector
    get() = when (this) {
        MarqueeLampMaterial.NEON -> Icons.Outlined.LineSelfieLight
        MarqueeLampMaterial.LED_MATRIX -> Icons.Outlined.LineGridOn
        MarqueeLampMaterial.EDITORIAL -> Icons.Outlined.LineFormatPaint
    }

internal data class MarqueeMoodPalette(
    val key: String,
    val label: String,
    val textColor: Color,
    val backgroundColor: Color,
)

@Composable
internal fun rememberMarqueeMoodPalettes(): List<MarqueeMoodPalette> {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val auroraLabel = stringResource(ResR.string.ui_marquee_palette_aurora)
    val sakuraLabel = stringResource(ResR.string.ui_marquee_palette_sakura)
    val nightLabel = stringResource(ResR.string.ui_marquee_palette_night)

    val aurora = MarqueeMoodPalette(
        key = "aurora",
        label = auroraLabel,
        textColor = glowingRoleColor(scheme.primary, value = 0.96f, minSat = 0.42f),
        backgroundColor = darkRoleBackdrop(scheme.primary),
    )
    val sakura = MarqueeMoodPalette(
        key = "sakura",
        label = sakuraLabel,
        textColor = glowingRoleColor(lerp(scheme.primary, scheme.tertiary, 0.48f), value = 0.97f, minSat = 0.34f),
        backgroundColor = darkRoleBackdrop(lerp(scheme.primary, scheme.tertiary, 0.5f)),
    )
    val night = MarqueeMoodPalette(
        key = "night",
        label = nightLabel,
        textColor = glowingRoleColor(scheme.secondary, value = 0.95f, minSat = 0.48f),
        backgroundColor = darkRoleBackdrop(scheme.secondary),
    )
    return listOf(aurora, sakura, night)
}

private fun glowingRoleColor(base: Color, value: Float, minSat: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    hsv[1] = hsv[1].coerceIn(minSat, 0.88f)
    hsv[2] = value.coerceIn(0.6f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}


private fun darkRoleBackdrop(base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    hsv[1] = hsv[1].coerceIn(0.18f, 0.48f)
    hsv[2] = 0.105f
    return Color(android.graphics.Color.HSVToColor(hsv))
}
