package com.wanbaohe.periodic

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.shifenmiao.core.R
import com.wanbaohe.core.interfaces.chemistry.Element

internal enum class Layer(val label: Int, val unit: String = "") {
    Families(R.string.periodic_family),
    Phases(R.string.periodic_phase, " K"),
    Negativity(R.string.periodic_negativity),
    Radius(R.string.periodic_radius, " pm"),
    Ionization(R.string.periodic_ionization, " eV");

    fun value(element: Element) = when (this) {
        Negativity -> element.electronegativity
        Radius -> element.radiusPm
        Ionization -> element.ionizationEv
        else -> null
    }
}

internal fun Float.display() = toString().removeSuffix(".0")
internal data class Tone(val container: Color, val ink: Color) {
    val fill = container.toArgb()
    val text = ink.toArgb()
}

// M3 container and on-container tones, with stable hues for scientific categories.
internal class Palette(scheme: ColorScheme) {
    private val light = scheme.surface.luminance() > 0.5f
    private fun pair(hue: Float): Tone = Tone(
        Color(ColorUtils.M3HCTToColor(hue, 30f, if (light) 90f else 30f)),
        Color(ColorUtils.M3HCTToColor(hue, 48f, if (light) 29f else 90f))
    )

    val neutral = Tone(scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
    val families = listOf(neutral, pair(23f), pair(65f), pair(259f), pair(190f), pair(125f),
        pair(157f), pair(300f), pair(215f), pair(341f), pair(42f))
    val phases = listOf(families[3], families[6], families[2], neutral)
    val heat = List(64) { step ->
        val fraction = step / 63f
        val hue = 268f - fraction * 245f
        val tone = if (light) 94f - fraction * 18f else 23f + fraction * 20f
        Tone(Color(ColorUtils.M3HCTToColor(hue, 34f, tone)), scheme.onSurface)
    }
}

internal class Scale(val layer: Layer, elements: List<Element>, val palette: Palette) {
    private val values = elements.mapNotNull(layer::value)
    val min = values.minOrNull() ?: 0f
    val max = values.maxOrNull() ?: 1f

    fun tone(element: Element, kelvin: Int): Tone = when (layer) {
        Layer.Families -> palette.families[element.family]
        Layer.Phases -> palette.phases[element.phaseAt(kelvin).ordinal]
        else -> layer.value(element)?.let {
            palette.heat[((it - min) / (max - min) * palette.heat.lastIndex).toInt()]
        } ?: palette.neutral
    }
}
