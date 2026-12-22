package com.wanbaohe.chinesezodiac.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 纯正 `MaterialTheme.colorScheme` 3D 渲染配色桥梁：
 * 完整萃取当前主题 9 大核心色彩角色 + 深浅色标识（112 字节小端序），实时驱动 C++ OpenGL ES 3.0 萌酷生肖与干支浑天仪着色器，
 * 搭配透明画布（alpha = 0）让 3D 舞台在任意动态壁纸与主题切换下都自然融合。
 */
@Immutable
data class ZodiacThemeHarmony(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val surfaceContainer: Color,
    val onSurface: Color,
    val isDark: Boolean,
) {
    fun toNativePayload(): ByteArray {
        val buf = ByteBuffer.allocate(112).order(ByteOrder.LITTLE_ENDIAN)
        fun putRgb(c: Color) {
            buf.putFloat(c.red)
            buf.putFloat(c.green)
            buf.putFloat(c.blue)
        }
        putRgb(primary)
        putRgb(onPrimary)
        putRgb(primaryContainer)
        putRgb(secondary)
        putRgb(secondaryContainer)
        putRgb(tertiary)
        putRgb(tertiaryContainer)
        putRgb(surfaceContainer)
        putRgb(onSurface)
        buf.putFloat(if (isDark) 1f else 0f)
        return buf.array()
    }

    companion object {
        fun fromColorScheme(colorScheme: ColorScheme): ZodiacThemeHarmony {
            val isDark = colorScheme.surface.luminance() < 0.5f
            // 浅色主题下对主色/强调色微调保真，让透明底上的 3D 玉瓷萌兽清晰鲜明、层次饱满
            val primary = if (isDark) {
                colorScheme.primary
            } else {
                lerp(colorScheme.primary, colorScheme.onPrimaryContainer, 0.14f)
            }
            val secondary = if (isDark) {
                colorScheme.secondary
            } else {
                lerp(colorScheme.secondary, colorScheme.onSecondaryContainer, 0.12f)
            }
            val tertiary = if (isDark) {
                colorScheme.tertiary
            } else {
                lerp(colorScheme.tertiary, colorScheme.onTertiaryContainer, 0.12f)
            }

            return ZodiacThemeHarmony(
                primary = primary,
                onPrimary = colorScheme.onPrimary,
                primaryContainer = colorScheme.primaryContainer,
                secondary = secondary,
                secondaryContainer = colorScheme.secondaryContainer,
                tertiary = tertiary,
                tertiaryContainer = colorScheme.tertiaryContainer,
                surfaceContainer = colorScheme.surfaceContainer,
                onSurface = colorScheme.onSurface,
                isDark = isDark,
            )
        }
    }
}
