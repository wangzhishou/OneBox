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

package com.wanbaohe.com.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/**
 * Utilities to generate perceptually harmonious decision wheel segment colors
 * using Material 3 HCT color space (avoiding muddy gray midpoints from RGB blending).
 */
object ColorGenerator {

    @Immutable
    data class SegmentColors(
        val background: Color,
        val content: Color
    )

    /**
     * Generates [count] perceptually balanced segment colors around the M3 HCT hue wheel.
     * Preserves a restrained ceramic glaze chroma and alternates subtle tone steps so
     * adjacent slices stay distinct without harsh borders or muddy RGB-blend midpoints.
     */
    fun generateSegmentBackgrounds(
        baseColor: Color,
        count: Int
    ): List<Color> {
        return generateHarmoniousWheelColors(
            baseColor = baseColor,
            count = count,
            isDark = null,
        )
    }

    /**
     * Theme-aware HCT wheel generator.
     *
     * @param baseColor Seed color defining the starting hue (and tone anchor when [isDark] is null).
     * @param count Number of sectors.
     * @param isDark Optional theme brightness override; when null, infers from [baseColor] tone.
     */
    fun generateHarmoniousWheelColors(
        baseColor: Color,
        count: Int,
        isDark: Boolean? = null
    ): List<Color> {
        if (count <= 0) return emptyList()
        val baseHct = FloatArray(3)
        ColorUtils.colorToM3HCT(baseColor.toOpaqueArgb(), baseHct)

        val darkMode = isDark ?: (baseHct[2] < 52f)
        val baseHue = baseHct[0]
        val baseChroma = if (baseHct[1] < 14f) 34f else baseHct[1].coerceIn(28f, 44f)
        val anchorTone = if (darkMode) 36f else 76f

        if (count == 1) {
            return listOf(Color(ColorUtils.M3HCTToColor(baseHue, baseChroma, anchorTone)))
        }

        // For small counts use a curated harmonic span (~72° per step); for larger counts span 360° evenly.
        val hueStep = if (count <= 4) 72f else 360f / count.toFloat()

        return List(count) { index ->
            val hue = (baseHue + index * hueStep) % 360f
            // Subtle rhythmic tone alternation (+/- 3.5) gives quiet borderless separation
            val toneWave = when {
                count % 2 == 0 -> if (index % 2 == 0) 3.2f else -3.2f
                else -> when (index % 3) {
                    0 -> 3.5f
                    1 -> 0f
                    else -> -3.5f
                }
            }
            val chromaWave = if (index % 2 == 0) 2.5f else -2.5f
            val tone = (anchorTone + toneWave).coerceIn(24f, 90f)
            val chroma = (baseChroma + chromaWave).coerceIn(22f, 46f)
            Color(ColorUtils.M3HCTToColor(hue, chroma, tone))
        }
    }

    /**
     * Adapts any stored sector color (including legacy bleached pastel colors) into a refined
     * satin-glaze tone that stays comfortable and legible under the active Light or Dark theme
     * without losing the user's chosen hue.
     */
    fun harmonizeSectorForTheme(color: Color, isDark: Boolean): Color {
        val hct = FloatArray(3)
        ColorUtils.colorToM3HCT(color.toOpaqueArgb(), hct)
        val hue = hct[0]
        val chroma = if (hct[1] < 8f) {
            // Preserve near-neutral grays intentionally
            hct[1]
        } else {
            hct[1].coerceIn(20f, if (isDark) 40f else 44f)
        }
        val tone = if (isDark) {
            // Map legacy bleached light colors smoothly into deep mineral glaze on dark themes
            if (hct[2] > 60f) {
                28f + ((hct[2] - 60f) / 40f) * 14f
            } else {
                hct[2].coerceIn(26f, 44f)
            }
        } else {
            if (hct[2] < 45f) {
                72f + (hct[2] / 45f) * 10f
            } else {
                hct[2].coerceIn(70f, 82f)
            }
        }
        return Color(ColorUtils.M3HCTToColor(hue, chroma, tone))
    }

    /**
     * Generates [SegmentColors] for each segment.
     */
    fun generateSegmentColors(
        baseColor: Color,
        count: Int
    ): List<SegmentColors> {
        return generateSegmentBackgrounds(baseColor, count).map { bg ->
            SegmentColors(
                background = bg,
                content = contentColorFor(bg)
            )
        }
    }

    /**
     * Returns a clean, tinted high-contrast ink color (>= 5.5:1) for [background].
     * Replaces harsh RGB inversion with restrained charcoal/ivory ink tinted subtly by hue.
     */
    fun contentColorFor(background: Color): Color {
        val bgArgb = background.toOpaqueArgb()
        val hct = FloatArray(3)
        ColorUtils.colorToM3HCT(bgArgb, hct)

        val darkInk = ColorUtils.M3HCTToColor(hct[0], 10f, 14f)
        val lightInk = ColorUtils.M3HCTToColor(hct[0], 8f, 95f)

        val cLight = ColorUtils.calculateContrast(lightInk, bgArgb)
        val cDark = ColorUtils.calculateContrast(darkInk, bgArgb)
        return Color(if (cLight >= cDark) lightInk else darkInk)
    }

    private fun Color.toOpaqueArgb(): Int {
        val argb = toArgb()
        return android.graphics.Color.argb(
            255,
            android.graphics.Color.red(argb),
            android.graphics.Color.green(argb),
            android.graphics.Color.blue(argb)
        )
    }

    fun changeChroma(color: Color, chroma: Float): Int {
        val hct = FloatArray(3)
        ColorUtils.colorToM3HCT(color.toArgb(), hct)
        return ColorUtils.M3HCTToColor(hct[0], (hct[1] + chroma), hct[2])
    }

    fun changeM3HCT(color: Color, hue: Float = 0f, chroma: Float = 0f, tone: Float = 0f): Color {
        val hct = FloatArray(3)
        ColorUtils.colorToM3HCT(color.toArgb(), hct)
        return Color(
            ColorUtils.M3HCTToColor(
                (hct[0] + hue).coerceAtLeast(0f).coerceAtMost(360f),
                (hct[1] + chroma),
                (hct[2] + tone).coerceAtLeast(0f).coerceAtMost(100f)
            )
        )
    }

    fun splitComplementaryPair(baseColor: Color): Pair<Color, Color> {
        val baseArgb = baseColor.toOpaqueArgb()
        val hct = FloatArray(3)
        ColorUtils.colorToM3HCT(baseArgb, hct)
        val h = hct[0]
        val c = hct[1].coerceIn(24f, 44f)
        val t = hct[2].coerceIn(32f, 84f)
        val left = Color(ColorUtils.M3HCTToColor((h - 150f + 360f) % 360f, c, t))
        val right = Color(ColorUtils.M3HCTToColor((h + 150f) % 360f, c, t))
        return left to right
    }
}
