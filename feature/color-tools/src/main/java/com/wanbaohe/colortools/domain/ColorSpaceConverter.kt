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

package com.wanbaohe.colortools.domain

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.wanbaohe.core.ui.theme.blend
import com.wanbaohe.core.ui.theme.toColor
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 色彩空间解析、格式化、混色、和谐色与 WCAG 对比度纯计算工具。
 *
 * 与 Compose UI 解耦，供信息页、调和页、混色页、色阶页与 AI 工具统一复用。
 */
internal object ColorSpaceConverter {

    /**
     * 解析十六进制颜色：#RGB / #RRGGBB / #AARRGGBB，`#` 可省略。
     * @return ARGB Int；非法输入返回 null。
     */
    fun parseHexToArgb(
        raw: String?,
        allowShorthand: Boolean = true
    ): Int? {
        val text = raw?.trim()?.removePrefix("#")?.uppercase(Locale.US).orEmpty()
        if (text.isEmpty()) return null
        return when (text.length) {
            3 -> if (allowShorthand) {
                val expanded = buildString(6) {
                    text.forEach { c ->
                        append(c)
                        append(c)
                    }
                }
                parseHexToArgb("FF$expanded", allowShorthand = false)
            } else {
                null
            }

            6 -> text.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            8 -> text.toLongOrNull(16)?.toInt()
            else -> null
        }
    }

    fun parseHexToColor(
        raw: String?,
        allowShorthand: Boolean = true
    ): Color? = parseHexToArgb(raw, allowShorthand = allowShorthand)?.let(::Color)

    fun formatHex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

    fun formatHexWithAlpha(argb: Int): String {
        val alpha = (argb ushr 24) and 0xFF
        return if (alpha == 0xFF) formatHex(argb) else String.format(Locale.US, "#%08X", argb)
    }

    fun formatHexWithAlpha(color: Color): String = formatHexWithAlpha(color.toArgb())

    fun formatRgb(color: Color): String {
        val r = (color.red * 255f).roundToInt()
        val g = (color.green * 255f).roundToInt()
        val b = (color.blue * 255f).roundToInt()
        return if (color.alpha < 1f) {
            val a = (color.alpha * 100f).roundToInt()
            "$r, $g, $b, $a%"
        } else {
            "$r, $g, $b"
        }
    }

    /**
     * 解析 RGB / RGBA 字符串：前 3 段为 0..255，可选第 4 段统一按百分比 0..100（`%` 可省略），
     * 与 [formatRgb] 的百分比展示保持同一刻度。
     */
    fun parseRgb(raw: String, fallbackAlpha: Float = 1f): Color? {
        val parts = raw.split(",").map { it.trim() }
        if (parts.size != 3 && parts.size != 4) return null
        val r = parts[0].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val g = parts[1].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val b = parts[2].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val alpha = if (parts.size == 4) {
            val pct = parts[3].removeSuffix("%").trim().toIntOrNull()
                ?.takeIf { it in 0..100 } ?: return null
            pct / 100f
        } else {
            fallbackAlpha
        }
        return Color(r / 255f, g / 255f, b / 255f, alpha)
    }

    fun formatHsv(color: Color): String {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        return "${hsv[0].roundToInt()}, ${(hsv[1] * 100f).roundToInt()}, ${(hsv[2] * 100f).roundToInt()}"
    }

    fun parseHsv(raw: String, alpha: Float = 1f): Color? {
        val parts = raw.split(",").map { it.trim() }
        if (parts.size != 3) return null
        val h = parts[0].toIntOrNull()?.takeIf { it in 0..360 } ?: return null
        val s = parts[1].toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        val v = parts[2].toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        val colorInt = AndroidColor.HSVToColor(
            (alpha.coerceIn(0f, 1f) * 255f).roundToInt(),
            floatArrayOf((h % 360).toFloat(), s / 100f, v / 100f)
        )
        return Color(colorInt)
    }

    fun formatHsl(color: Color): String {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        return "${hsl[0].roundToInt()}, ${(hsl[1] * 100f).roundToInt()}, ${(hsl[2] * 100f).roundToInt()}"
    }

    fun parseHsl(raw: String, alpha: Float = 1f): Color? {
        val parts = raw.split(",").map { it.trim() }
        if (parts.size != 3) return null
        val h = parts[0].toIntOrNull()?.takeIf { it in 0..360 } ?: return null
        val s = parts[1].toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        val l = parts[2].toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        val rgb = ColorUtils.HSLToColor(floatArrayOf((h % 360).toFloat(), s / 100f, l / 100f))
        return Color(rgb).copy(alpha = alpha.coerceIn(0f, 1f))
    }

    fun formatCmyk(color: Color): String {
        val k = 1f - maxOf(color.red, color.green, color.blue)
        val denom = 1f - k
        val c = if (denom > 0f) (1f - color.red - k) / denom else 0f
        val m = if (denom > 0f) (1f - color.green - k) / denom else 0f
        val y = if (denom > 0f) (1f - color.blue - k) / denom else 0f
        return "${(c * 100f).roundToInt()}, ${(m * 100f).roundToInt()}, ${(y * 100f).roundToInt()}, ${(k * 100f).roundToInt()}"
    }

    fun parseCmyk(raw: String, alpha: Float = 1f): Color? {
        val parts = raw.split(",").map { it.trim() }
        if (parts.size != 4) return null
        val c = parts[0].toIntOrNull()?.takeIf { it in 0..100 }?.div(100f) ?: return null
        val m = parts[1].toIntOrNull()?.takeIf { it in 0..100 }?.div(100f) ?: return null
        val y = parts[2].toIntOrNull()?.takeIf { it in 0..100 }?.div(100f) ?: return null
        val k = parts[3].toIntOrNull()?.takeIf { it in 0..100 }?.div(100f) ?: return null
        val r = ((1f - c) * (1f - k)).coerceIn(0f, 1f)
        val g = ((1f - m) * (1f - k)).coerceIn(0f, 1f)
        val b = ((1f - y) * (1f - k)).coerceIn(0f, 1f)
        return Color(r, g, b, alpha.coerceIn(0f, 1f))
    }

    fun formatCssRgba(color: Color): String {
        val r = (color.red * 255f).roundToInt()
        val g = (color.green * 255f).roundToInt()
        val b = (color.blue * 255f).roundToInt()
        return if (color.alpha < 1f) {
            String.format(Locale.US, "rgba(%d, %d, %d, %.2f)", r, g, b, color.alpha)
        } else {
            "rgb($r, $g, $b)"
        }
    }

    fun formatComposeColor(color: Color): String {
        return String.format(Locale.US, "Color(0x%08X)", color.toArgb())
    }

    /**
     * 按线性步进将 [base] 混合到 [target]，共返回 [variations] 个色块。
     * 首色为 [base]（0%），末色精确达到 [maxPercent]。
     */
    fun mixColors(
        base: Color,
        target: Color,
        variations: Int,
        maxPercent: Float = 1f
    ): List<Color> {
        val count = variations.coerceAtLeast(1)
        val clampedMax = maxPercent.coerceIn(0f, 1f)
        if (count == 1) return listOf(base)
        return List(count) { index ->
            val percent = (index.toFloat() / (count - 1)) * clampedMax
            base.blend(target, percent)
        }
    }

    fun applyHarmony(
        color: Color,
        type: HarmonyType
    ): List<Color> {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        val (h, s, v) = hsv
        return type.hueOffsets.map { offset ->
            val targetHue = ((h + offset) % 360f + 360f) % 360f
            AndroidColor.HSVToColor(floatArrayOf(targetHue, s, v))
                .toColor()
                .copy(alpha = color.alpha)
        }
    }

    /**
     * 计算 WCAG 2.1 前景色与背景色的对比度（自动将半透明前景色叠合到背景色上）。
     */
    fun calculateWcagContrast(
        foreground: Color,
        background: Color
    ): WcagContrastResult {
        val effectiveBg = if (background.alpha < 1f) {
            background.compositeOver(Color.White)
        } else {
            background
        }
        val effectiveFg = if (foreground.alpha < 1f) {
            foreground.compositeOver(effectiveBg)
        } else {
            foreground
        }
        val l1 = effectiveFg.luminance()
        val l2 = effectiveBg.luminance()
        val ratio = (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
        return WcagContrastResult(
            ratio = ratio,
            passAaNormal = ratio >= 4.5f,
            passAaLarge = ratio >= 3.0f,
            passAaaNormal = ratio >= 7.0f,
            passAaaLarge = ratio >= 4.5f
        )
    }
}

internal enum class HarmonyType(
    val key: String,
    val hueOffsets: List<Float>
) {
    COMPLEMENTARY("complementary", listOf(0f, 180f)),
    ANALOGOUS("analogous", listOf(0f, 30f, -30f)),
    ANALOGOUS_COMPLEMENTARY("analogous_complementary", listOf(0f, 30f, -30f, 180f)),
    TRIADIC("triadic", listOf(0f, 120f, -120f)),
    SPLIT_COMPLEMENTARY("split_complementary", listOf(0f, 150f, -150f)),
    TETRADIC("tetradic", listOf(0f, 30f, 180f, 210f)),
    SQUARE("square", listOf(0f, 90f, 180f, 270f));

    companion object {
        val allKeys: List<String> = entries.map { it.key }
        fun fromKey(key: String?): HarmonyType? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

internal data class WcagContrastResult(
    val ratio: Float,
    val passAaNormal: Boolean,
    val passAaLarge: Boolean,
    val passAaaNormal: Boolean,
    val passAaaLarge: Boolean
) {
    val formattedRatio: String
        get() = String.format(Locale.US, "%.2f:1", ratio)
}
