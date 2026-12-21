package com.wanbaohe.constellation.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 纯正 Material 3 `colorScheme` 多角色协同配色引擎：
 * 彻底摒弃脱离主题的硬算补色，全部取材自当前主题的 [ColorScheme] 原生色彩角色：
 * - primary：`colorScheme.primary`（主星座、主星环、主文字高亮）
 * - complementary：`colorScheme.tertiary`（M3 官方设计的和谐对比强调色：合盘对象星座、次级光环、AI 强调）
 * - inverted：`colorScheme.onPrimaryContainer` / `colorScheme.inverseSurface`（高对比反相星核与锐利骨架）
 * - triadicA：`colorScheme.secondary`（次级星云、双螺旋引力桥 A 股、行星轨道）
 * - triadicB：`lerp(colorScheme.primary, colorScheme.tertiary, 0.55f)` / `colorScheme.inversePrimary`（第三和谐过渡色：双螺旋引力桥 B 股、星尘氛围）
 */
@Immutable
data class ConstellationThemeHarmony(
    val bg: Color,
    val primary: Color,
    val complementary: Color,
    val inverted: Color,
    val triadicA: Color,
    val triadicB: Color,
    val isDark: Boolean,
) {
    fun toNativePayload(): ByteArray {
        val buf = ByteBuffer.allocate(76).order(ByteOrder.LITTLE_ENDIAN)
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
        buf.putFloat(if (isDark) 1f else 0f)
        return buf.array()
    }

    companion object {
        fun fromColorScheme(colorScheme: ColorScheme): ConstellationThemeHarmony {
            val isDark = colorScheme.surface.luminance() < 0.5f

            // 全部直接取材 MaterialTheme.colorScheme 多角色，浅色下适当往 on*Container 压深确保 3D 星图清晰饱满
            val primary = if (isDark) {
                colorScheme.primary
            } else {
                lerp(colorScheme.primary, colorScheme.onPrimaryContainer, 0.26f)
            }

            val tertiaryAccent = if (isDark) {
                colorScheme.tertiary
            } else {
                lerp(colorScheme.tertiary, colorScheme.onTertiaryContainer, 0.24f)
            }

            val secondaryAccent = if (isDark) {
                colorScheme.secondary
            } else {
                lerp(colorScheme.secondary, colorScheme.onSecondaryContainer, 0.22f)
            }

            // 第三过渡色：在 primary、tertiary、inversePrimary 之间取纯正 M3 和谐色
            val bridgeBlend = if (isDark) {
                lerp(colorScheme.inversePrimary, colorScheme.tertiary, 0.45f)
            } else {
                lerp(colorScheme.primary, colorScheme.tertiary, 0.52f)
            }

            val inverted = if (isDark) {
                lerp(colorScheme.onSurface, colorScheme.primaryContainer, 0.25f)
            } else {
                lerp(colorScheme.onPrimaryContainer, colorScheme.inverseSurface, 0.40f)
            }

            val bg = if (isDark) colorScheme.surfaceContainerLowest else colorScheme.surface

            return ConstellationThemeHarmony(
                bg = bg,
                primary = primary,
                complementary = tertiaryAccent,
                inverted = inverted,
                triadicA = secondaryAccent,
                triadicB = bridgeBlend,
                isDark = isDark,
            )
        }
    }
}
