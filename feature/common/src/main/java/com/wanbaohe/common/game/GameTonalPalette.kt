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
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.common.game

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults

/**
 * 原生引擎小游戏（解压弹球 / 活下来 30 秒等）共用的 M3 容器色阶调色板。
 *
 * 与首页 [TonalCardPaletteDefaults] 保持同一套柔和容器色阶，搭配 `error` /
 * `errorContainer` 及各 `on*Container` 前景色，自动适配浅色、深色、AMOLED 及所有自定义主题。
 */
@Immutable
data class GameTonalPalette(
    val border: Color,
    val borderInk: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val errorContainer: Color,
    val errorInk: Color,
    val onErrorContainer: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
)

private const val ACHROMATIC_SATURATION = 0.08f
private const val LIGHT_SECONDARY_SATURATION = 0.28f
private const val LIGHT_SECONDARY_LUMINANCE = 0.65f
private const val DARK_SECONDARY_SATURATION = 0.22f
private const val DARK_SECONDARY_LIGHTNESS = 0.30f

private fun harmonizeSecondaryTile(color: Color, isLight: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = when {
        hsl[1] < ACHROMATIC_SATURATION -> 0f
        isLight -> minOf(hsl[1], LIGHT_SECONDARY_SATURATION).coerceAtLeast(0.18f)
        else -> minOf(hsl[1], DARK_SECONDARY_SATURATION).coerceAtLeast(0.14f)
    }
    hsl[2] = if (isLight) {
        solveLightnessForLuminance(hsl, LIGHT_SECONDARY_LUMINANCE)
    } else {
        DARK_SECONDARY_LIGHTNESS
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun solveLightnessForLuminance(hsl: FloatArray, targetLuminance: Float): Float {
    var low = 0f
    var high = 1f
    repeat(12) {
        val mid = (low + high) * 0.5f
        hsl[2] = mid
        val lum = Color(ColorUtils.HSLToColor(hsl)).luminance()
        if (lum < targetLuminance) low = mid else high = mid
    }
    return (low + high) * 0.5f
}

@Composable
fun rememberGameTonalPalette(): GameTonalPalette {
    val colorScheme = MaterialTheme.colorScheme
    val isLight = colorScheme.surface.luminance() > 0.5f

    val tonedPrimary = TonalCardPaletteDefaults.tonedContainer(colorScheme.primaryContainer)
    val tonedTertiary = TonalCardPaletteDefaults.tonedContainer(colorScheme.tertiaryContainer)
    val tonedError = TonalCardPaletteDefaults.tonedContainer(colorScheme.errorContainer)

    val onPrimary = TonalCardPaletteDefaults.tonedContent(colorScheme.onPrimaryContainer)
    val onSecondary = TonalCardPaletteDefaults.tonedContent(colorScheme.onSecondaryContainer)
    val onTertiary = TonalCardPaletteDefaults.tonedContent(colorScheme.onTertiaryContainer)
    val onNeutral = TonalCardPaletteDefaults.tonedContent(colorScheme.onSurfaceVariant)
    val onError = TonalCardPaletteDefaults.tonedContent(colorScheme.onErrorContainer)

    return remember(
        colorScheme,
        isLight,
        tonedPrimary,
        tonedTertiary,
        tonedError,
        onPrimary,
        onSecondary,
        onTertiary,
        onNeutral,
        onError,
    ) {
        val primaryTile = if (isLight) {
            lerp(colorScheme.surface, tonedPrimary, 0.64f)
        } else {
            lerp(tonedPrimary, onPrimary, 0.08f)
        }
        val secondaryTile = harmonizeSecondaryTile(colorScheme.secondaryContainer, isLight)
        val tertiaryTile = if (isLight) {
            lerp(colorScheme.surface, tonedTertiary, 0.66f)
        } else {
            lerp(tonedTertiary, onTertiary, 0.08f)
        }
        val neutralTile = if (isLight) {
            lerp(colorScheme.surface, colorScheme.surfaceContainerHighest, 0.88f)
        } else {
            lerp(colorScheme.surfaceContainerHighest, colorScheme.onSurfaceVariant, 0.14f)
        }
        val errorTile = if (isLight) {
            lerp(colorScheme.surface, tonedError, 0.68f)
        } else {
            lerp(tonedError, colorScheme.error, 0.14f)
        }
        val wallTile = if (isLight) {
            lerp(colorScheme.surfaceContainerHighest, colorScheme.onSurfaceVariant, 0.36f)
        } else {
            lerp(colorScheme.surfaceContainerHigh, colorScheme.outline, 0.24f)
        }
        val errorInk = colorScheme.error
        val secondaryAccent = lerp(onSecondary, onPrimary, 0.35f)
        val tertiaryAccent = lerp(onTertiary, errorInk, 0.30f)

        GameTonalPalette(
            border = wallTile,
            borderInk = onNeutral,
            primaryContainer = primaryTile,
            onPrimaryContainer = onPrimary,
            secondaryContainer = secondaryTile,
            onSecondaryContainer = onSecondary,
            tertiaryContainer = tertiaryTile,
            onTertiaryContainer = onTertiary,
            neutralContainer = neutralTile,
            onNeutralContainer = onNeutral,
            errorContainer = errorTile,
            errorInk = errorInk,
            onErrorContainer = onError,
            primaryAccent = onPrimary,
            secondaryAccent = secondaryAccent,
            tertiaryAccent = tertiaryAccent,
        )
    }
}
