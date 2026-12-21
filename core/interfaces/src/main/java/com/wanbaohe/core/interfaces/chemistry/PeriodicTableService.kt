package com.wanbaohe.core.interfaces.chemistry

interface PeriodicTableService {
    /** Indexed by atomic number minus one, independent of display language. */
    val elements: List<Element>

    fun search(query: String, names: List<String>): List<Element>
}

enum class Phase { Solid, Liquid, Gas, Unknown }

data class Element(
    val number: Int,
    val symbol: String,
    val period: Int,
    /** Zero for the two detached f-block rows. */
    val group: Int,
    val family: Int,
    val mass: String,
    val meltingK: Float?,
    val boilingK: Float?,
    val electronegativity: Float?,
    val radiusPm: Float?,
    val ionizationEv: Float?,
    val shells: List<Int>,
) {
    val sublimationK: Float? get() = when (number) {
        6 -> 3915f
        33 -> 887f
        else -> null
    }

    /** Approximate equilibrium phase at 1 atm. Do not extrapolate past missing thresholds. */
    fun phaseAt(kelvin: Int): Phase {
        sublimationK?.let { return if (kelvin < it) Phase.Solid else Phase.Gas }
        return when {
            boilingK != null && kelvin >= boilingK -> Phase.Gas
            number == 2 -> Phase.Liquid
            meltingK == null -> Phase.Unknown
            kelvin < meltingK -> Phase.Solid
            boilingK == null -> Phase.Unknown
            else -> Phase.Liquid
        }
    }
}
