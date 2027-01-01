package com.wanbaohe.core.ui.widget.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState

/** Keep the scenery inside the masthead. The rest of the window uses the normal surface. */
@Composable
internal fun DuskLandscape(scheme: ColorScheme) {
    Landscape(Modifier.fillMaxSize(), scheme, WindowInsets.statusBars)
}

/** Draw the same ridges inside a glass container, leaving its material visible through the mist. */
@Composable
fun DuskCardLandscape(modifier: Modifier = Modifier) {
    // Keep one sun when the same landscape is already visible above the card.
    val settings = LocalSettingsState.current
    val window = LocalWindowInfo.current.containerSize
    val hasMastheadSun = settings.isMeshGradientBackgroundEnabled &&
        settings.gradientBackgroundStyle == GradientBackgroundStyle.Dusk &&
        settings.customBackgroundImageUri == null && window.width <= window.height
    Landscape(modifier, MaterialTheme.colorScheme, bars = null, showSun = !hasMastheadSun)
}

@Composable
private fun Landscape(
    modifier: Modifier,
    scheme: ColorScheme,
    bars: WindowInsets?,
    showSun: Boolean = true,
) {
    Box(modifier.drawWithCache {
        val inCard = bars == null
        val width = size.width
        val height = if (bars == null) {
            size.height
        } else {
            (bars.getTop(this) + 172.dp.toPx()).coerceAtMost(size.height * .38f)
        }
        if (height <= 0f || width <= 0f) return@drawWithCache onDrawBehind {}
        val dark = scheme.surface.luminance() < .5f
        val surface = if (inCard) scheme.surfaceContainer else scheme.surface
        val fade = if (inCard) Color.Transparent else surface
        val mirror = layoutDirection == LayoutDirection.Rtl
        val sky = lerp(surface, scheme.secondary, if (dark) .18f else .12f)
        val horizon = lerp(surface, scheme.primary, if (dark) .36f else .42f)
        val dusk = lerp(scheme.tertiaryContainer, scheme.secondaryContainer, .26f)
        // In cards, leave the upper trailing corner free for actions.
        val radius = minOf(height * .072f, width * .044f)
        val center = if (inCard) {
            Offset(width * .69f, height * .46f)
        } else {
            Offset(width * .66f, height * .195f)
        }
        // Derive a warm counterpart to the theme. Cap contrast where text can cross the disc.
        val hct = FloatArray(3)
        ColorUtils.colorToM3HCT(scheme.primary.toArgb(), hct)
        val warmth = Color(ColorUtils.M3HCTToColor(
            (hct[0] + 158f) % 360f, hct[1].coerceAtMost(46f), if (dark) 83f else 77f,
        ))
        val disc = lerp(sky, warmth, when {
            !inCard && width < 360.dp.toPx() -> .32f
            dark -> .48f
            else -> .90f
        })
        val air = if (inCard) null else Brush.verticalGradient(
            listOf(sky, lerp(surface, dusk, .21f), surface), endY = height,
        )
        val glow = Brush.radialGradient(
            listOf(lerp(sky, warmth, if (dark) .22f else .42f), Color.Transparent),
            center = center,
            radius = height * .77f,
        )
        // Lower the crest along with the sun, retaining the fade at the bottom edge.
        fun y(fraction: Float) = height * (if (inCard) .32f + .68f * fraction else fraction)
        fun ridge(vararg points: Float): Path = Path().apply {
            moveTo(0f, height)
            for (i in points.indices step 2) lineTo(width * points[i], y(points[i + 1]))
            lineTo(width, height)
            close()
        }
        val distant = ridge(
            0f, .65f, .34f, .58f, .42f, .56f, .49f, .50f, .52f, .51f, .58f, .46f,
            .62f, .49f, .68f, .47f, .72f, .43f, .76f, .42f, .81f, .35f, .83f, .36f,
            .88f, .32f, .91f, .33f, .96f, .29f, 1f, .26f,
        )
        val middle = ridge(
            0f, .58f, .12f, .62f, .25f, .60f, .33f, .62f, .43f, .58f, .54f, .55f,
            .60f, .57f, .67f, .51f, .74f, .48f, .79f, .49f, .84f, .44f, .90f, .42f,
            .96f, .36f, 1f, .35f,
        )
        val near = ridge(
            0f, .52f, .08f, .57f, .18f, .59f, .28f, .65f, .36f, .66f, .48f, .69f,
            .58f, .66f, .68f, .61f, .77f, .59f, .84f, .53f, .88f, .52f, .94f, .45f,
            1f, .41f,
        )
        fun mist(strength: Float, end: Float) = Brush.verticalGradient(
            listOf(lerp(surface, horizon, strength), fade), startY = y(.36f), endY = y(end),
        )
        val farPaint = mist(.46f, .63f)
        val midPaint = mist(.76f, .78f)
        val nearPaint = mist(1f, 1f)
        val veil = Brush.horizontalGradient(
            listOf(surface, Color.Transparent), endX = width * .64f,
        )
        val area = Size(width, height)
        onDrawBehind {
            scale(if (mirror) -1f else 1f, 1f) {
                if (air != null) drawRect(air, size = area)
                drawRect(glow, size = area)
                if (showSun && (inCard || width <= size.height)) drawCircle(disc, radius, center)
                drawPath(distant, farPaint)
                drawPath(middle, midPaint)
                drawPath(near, nearPaint)
                drawRect(veil, size = area)
            }
        }
    })
}
