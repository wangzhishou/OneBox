package com.wanbaohe.constellation.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAquarius
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAries
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCancer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCapricorn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGemini
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLeo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLibra
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePisces
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSagittarius
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScorpio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTaurus
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVirgo
import com.wanbaohe.constellation.R
import com.wanbaohe.core.interfaces.constellation.FourSymbol
import com.wanbaohe.core.interfaces.constellation.ZodiacElement
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

@Composable
internal fun StarGlassPanel(
    style: GlassStyle,
    shape: Shape,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        style = style,
        shape = shape,
        borderWidth = 0.dp,
    ) {
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

fun zodiacLineIcon(index: Int): ImageVector = when (((index % 12) + 12) % 12) {
    0 -> Icons.Outlined.LineAries
    1 -> Icons.Outlined.LineTaurus
    2 -> Icons.Outlined.LineGemini
    3 -> Icons.Outlined.LineCancer
    4 -> Icons.Outlined.LineLeo
    5 -> Icons.Outlined.LineVirgo
    6 -> Icons.Outlined.LineLibra
    7 -> Icons.Outlined.LineScorpio
    8 -> Icons.Outlined.LineSagittarius
    9 -> Icons.Outlined.LineCapricorn
    10 -> Icons.Outlined.LineAquarius
    else -> Icons.Outlined.LinePisces
}

@StringRes
fun zodiacNameRes(index: Int): Int = when (((index % 12) + 12) % 12) {
    0 -> R.string.constellation_sign_aries
    1 -> R.string.constellation_sign_taurus
    2 -> R.string.constellation_sign_gemini
    3 -> R.string.constellation_sign_cancer
    4 -> R.string.constellation_sign_leo
    5 -> R.string.constellation_sign_virgo
    6 -> R.string.constellation_sign_libra
    7 -> R.string.constellation_sign_scorpio
    8 -> R.string.constellation_sign_sagittarius
    9 -> R.string.constellation_sign_capricorn
    10 -> R.string.constellation_sign_aquarius
    else -> R.string.constellation_sign_pisces
}

@StringRes
fun elementLabelRes(element: ZodiacElement): Int = when (element) {
    ZodiacElement.FIRE -> R.string.constellation_element_fire
    ZodiacElement.EARTH -> R.string.constellation_element_earth
    ZodiacElement.AIR -> R.string.constellation_element_air
    ZodiacElement.WATER -> R.string.constellation_element_water
}

@StringRes
fun fourSymbolLabelRes(symbol: FourSymbol): Int = when (symbol) {
    FourSymbol.AZURE_DRAGON -> R.string.constellation_symbol_azure_dragon
    FourSymbol.BLACK_TORTOISE -> R.string.constellation_symbol_black_tortoise
    FourSymbol.WHITE_TIGER -> R.string.constellation_symbol_white_tiger
    FourSymbol.VERMILION_BIRD -> R.string.constellation_symbol_vermilion_bird
}

@StringRes
fun harmonicLabelRes(type: String): Int = when (type) {
    "trine" -> R.string.constellation_aspect_trine
    "sextile" -> R.string.constellation_aspect_sextile
    "conjunction" -> R.string.constellation_aspect_conjunction
    "opposition" -> R.string.constellation_aspect_opposition
    "square" -> R.string.constellation_aspect_square
    "semisextile" -> R.string.constellation_aspect_semisextile
    else -> R.string.constellation_aspect_quincunx
}
