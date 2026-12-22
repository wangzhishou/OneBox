package com.wanbaohe.constellation.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 夜空与玻璃控件共享的深色主题，RGB 顺序对应原生 SetTheme。 */
@Immutable
data class ConstellationThemeHarmony(
    val bg: Color,
    val primary: Color,
    val complementary: Color,
    val inverted: Color,
    val triadicA: Color,
    val triadicB: Color,
) {
    fun toNativePayload(): ByteArray {
        val buf = ByteBuffer.allocate(72).order(ByteOrder.LITTLE_ENDIAN)
        fun putRgb(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
        }
        putRgb(bg)
        putRgb(primary)
        putRgb(complementary)
        putRgb(inverted)
        putRgb(triadicA)
        putRgb(triadicB)
        return buf.array()
    }

    companion object {
        fun fromColorScheme(colorScheme: ColorScheme) = ConstellationThemeHarmony(
            bg = colorScheme.surfaceContainerLowest,
            primary = colorScheme.primary,
            complementary = colorScheme.tertiary,
            inverted = lerp(colorScheme.onSurface, colorScheme.primaryContainer, 0.25f),
            triadicA = colorScheme.secondary,
            triadicB = lerp(colorScheme.inversePrimary, colorScheme.tertiary, 0.45f),
        )
    }
}
