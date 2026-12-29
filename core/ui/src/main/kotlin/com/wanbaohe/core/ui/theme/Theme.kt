/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.core.ui.theme

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.t8rin.dynamic.theme.DynamicTheme
import com.t8rin.dynamic.theme.rememberDynamicThemeState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.rememberAppColorTuple
import com.shifenmiao.theme.AppAdaptiveProvider
import com.wanbaohe.base.ui.card.ProvideTonalCardPalettes
import com.wanbaohe.core.ui.widget.glass.MeshGradientBackground
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.CornerRadiusScale
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@SuppressLint("NewApi")
@Composable
fun ImageToolboxTheme(
    content: @Composable () -> Unit
) {
    val settingsState = LocalSettingsState.current
    // 组合结束后再写入，绘制阶段的 ThemeCorners 才能读到最新缩放。
    val shapesType = settingsState.shapesType
    SideEffect { CornerRadiusScale.type = shapesType }
    DynamicTheme(
        typography = rememberTypography(settingsState.font),
        state = rememberDynamicThemeState(rememberAppColorTuple()),
        colorBlindType = settingsState.colorBlindType,
        defaultColorTuple = settingsState.appColorTuple,
        dynamicColor = settingsState.isDynamicColors,
        amoledMode = settingsState.isAmoledMode,
        isDarkTheme = settingsState.isNightMode,
        contrastLevel = settingsState.themeContrastLevel,
        style = settingsState.themeStyle,
        specVersion = settingsState.themeColorSpec,
        isInvertColors = settingsState.isInvertThemeColors,
        content = {
            AppAdaptiveProvider {
                val colorScheme = modifiedColorScheme()
                if (settingsState.isExpressiveTheme) {
                    // Material 3 Expressive: 2025 色彩规范 + 表达性(弹簧)动效 + 表达性形状
                    // 显式透传外层 DynamicTheme 的 typography，避免自定义字体与 CJK 行高被默认 Expressive 排版覆盖
                    MaterialExpressiveTheme(
                        colorScheme = colorScheme,
                        motionScheme = MotionScheme.expressive(),
                        shapes = modifiedShapes(),
                        typography = MaterialTheme.typography,
                        content = content
                    )
                } else {
                    MaterialTheme(
                        motionScheme = CustomMotionScheme,
                        colorScheme = colorScheme,
                        shapes = modifiedShapes(),
                        typography = MaterialTheme.typography,
                        content = content
                    )
                }
            }
        }
    )
}

@Composable
fun ImageToolboxThemeSurface(
    content: @Composable BoxScope.() -> Unit
) {
    ImageToolboxTheme {
        ProvideTonalCardPalettes {
            MeshGradientBackground { content() }
        }
    }
}


@Composable
internal fun modifiedShapes(): Shapes {
    val shapes = MaterialTheme.shapes
    val shapesType = LocalSettingsState.current.shapesType

    // 保留 M3 1.5 / Expressive 的圆角阶梯（4/8/12/16/20/24/28/32dp），
    // 全部经 AutoCornersShape 包装，保证主题圆角滑杆可平滑缩放到 0dp 矩形。
    return remember(shapes, shapesType) {
        shapes.copy(
            extraSmall = AutoCornersShape(4.dp, shapesType),
            small = AutoCornersShape(8.dp, shapesType),
            medium = AutoCornersShape(OneBoxDesignSystem.smallRadius, shapesType),
            large = AutoCornersShape(OneBoxDesignSystem.mediumRadius, shapesType),
            extraLarge = AutoCornersShape(
                topStart = shapes.extraLarge.topStart,
                topEnd = shapes.extraLarge.topEnd,
                bottomEnd = shapes.extraLarge.bottomEnd,
                bottomStart = shapes.extraLarge.bottomStart,
                shapesType = shapesType
            ),
            largeIncreased = AutoCornersShape(OneBoxDesignSystem.largeRadius, shapesType),
            extraLargeIncreased = AutoCornersShape(
                topStart = shapes.extraLargeIncreased.topStart,
                topEnd = shapes.extraLargeIncreased.topEnd,
                bottomEnd = shapes.extraLargeIncreased.bottomEnd,
                bottomStart = shapes.extraLargeIncreased.bottomStart,
                shapesType = shapesType
            ),
            extraExtraLarge = AutoCornersShape(
                topStart = shapes.extraExtraLarge.topStart,
                topEnd = shapes.extraExtraLarge.topEnd,
                bottomEnd = shapes.extraExtraLarge.bottomEnd,
                bottomStart = shapes.extraExtraLarge.bottomStart,
                shapesType = shapesType
            )
        )
    }
}

@Composable
internal fun modifiedColorScheme(): ColorScheme {
    val scheme = MaterialTheme.colorScheme
    val contrastLevel = LocalSettingsState.current.themeContrastLevel

    return remember(scheme, contrastLevel) {
        val isLight = scheme.surface.luminance() > 0.5f
        val (primaryContainer, onPrimaryContainer) = guardContainerPair(
            container = scheme.primaryContainer,
            content = scheme.onPrimaryContainer,
            isLight = isLight,
        )
        val (secondaryContainer, onSecondaryContainer) = guardContainerPair(
            container = scheme.secondaryContainer,
            content = scheme.onSecondaryContainer,
            isLight = isLight,
        )
        val (tertiaryContainer, onTertiaryContainer) = guardContainerPair(
            container = scheme.tertiaryContainer,
            content = scheme.onTertiaryContainer,
            isLight = isLight,
        )
        val (onSurface, onSurfaceVariant) = guardLightSurfaceContentPair(
            onSurface = scheme.onSurface,
            onSurfaceVariant = scheme.onSurfaceVariant,
            isLight = isLight,
            contrastLevel = contrastLevel,
        )
        val onBackground = if (scheme.onBackground == scheme.onSurface) {
            onSurface
        } else {
            guardLightSurfaceInk(
                color = scheme.onBackground,
                isLight = isLight,
                contrastLevel = contrastLevel,
            )
        }
        scheme.copy(
            background = if (isLight) Color.White else scheme.background,
            surface = if (isLight) Color.White else scheme.surface,
            onBackground = onBackground,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariant,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            errorContainer = scheme.errorContainer.blend(
                color = scheme.primary,
                fraction = 0.15f
            ),
        )
    }
}

/**
 * 浅色模式下纯白底配利落黑字的 HCT 护栏（仅在标准对比度生效，高对比度无障碍模式原样放行）：
 * - 配合浅色纯白 `surface`/`background`，将主文字 `onSurface` 锚定在 Tone ≤ 10、低彩度近纯黑，
 *   让中文排版保持干净锐利的白底黑字观感；
 * - `onSurfaceVariant` 锚定至 ≥ Tone 38（并与 `onSurface` 拉开 ≥ 24 阶明度差），
 *   保留主标题与副标题/线性图标之间清晰的层次区分。
 */
private fun guardLightSurfaceContentPair(
    onSurface: Color,
    onSurfaceVariant: Color,
    isLight: Boolean,
    contrastLevel: Double,
): Pair<Color, Color> {
    if (!isLight || contrastLevel > 0.0) return onSurface to onSurfaceVariant

    val primaryHct = FloatArray(3)
    val variantHct = FloatArray(3)
    ColorUtils.colorToM3HCT(onSurface.toArgb(), primaryHct)
    ColorUtils.colorToM3HCT(onSurfaceVariant.toArgb(), variantHct)

    val safePrimaryTone = primaryHct[2].coerceAtMost(GUARD_LIGHT_ON_SURFACE_MAX_TONE)
    val safePrimaryChroma = primaryHct[1].coerceAtMost(GUARD_NEUTRAL_CONTENT_MAX_CHROMA)
    val safeVariantTone = variantHct[2].coerceAtLeast(
        maxOf(GUARD_LIGHT_ON_SURFACE_VARIANT_MIN_TONE, safePrimaryTone + GUARD_LIGHT_SURFACE_TONE_GAP)
    )
    return Color(ColorUtils.M3HCTToColor(primaryHct[0], safePrimaryChroma, safePrimaryTone)) to
        Color(ColorUtils.M3HCTToColor(variantHct[0], variantHct[1], safeVariantTone))
}

private fun guardLightSurfaceInk(
    color: Color,
    isLight: Boolean,
    contrastLevel: Double,
): Color {
    if (!isLight || contrastLevel > 0.0) return color
    val hct = FloatArray(3)
    ColorUtils.colorToM3HCT(color.toArgb(), hct)
    val safeTone = hct[2].coerceAtMost(GUARD_LIGHT_ON_SURFACE_MAX_TONE)
    val safeChroma = hct[1].coerceAtMost(GUARD_NEUTRAL_CONTENT_MAX_CHROMA)
    return Color(ColorUtils.M3HCTToColor(hct[0], safeChroma, safeTone))
}

/**
 * 容器与前景色的全局 HCT 护栏：
 * - Spec2021 柔和容器基本原样放行；
 * - Spec2025 / Fidelity / Content 产出的高彩深底（如 Tone 58、C=80）和近纯黑/反白前景色
 *   被柔和收回同一视觉家族，避免全 App 滑块、开关、按钮、横幅出现荧光块与黑字。
 */
private fun guardContainerPair(
    container: Color,
    content: Color,
    isLight: Boolean,
): Pair<Color, Color> {
    val containerHct = FloatArray(3)
    val contentHct = FloatArray(3)
    ColorUtils.colorToM3HCT(container.toArgb(), containerHct)
    ColorUtils.colorToM3HCT(content.toArgb(), contentHct)

    val containerChroma = containerHct[1]
    val safeContainerTone = if (isLight) {
        containerHct[2].coerceAtLeast(GUARD_LIGHT_CONTAINER_MIN_TONE)
    } else {
        containerHct[2].coerceIn(GUARD_DARK_CONTAINER_MIN_TONE, GUARD_DARK_CONTAINER_MAX_TONE)
    }
    val safeContainerChroma = containerChroma.coerceAtMost(GUARD_CONTAINER_MAX_CHROMA)
    val safeContainer = Color(
        ColorUtils.M3HCTToColor(containerHct[0], safeContainerChroma, safeContainerTone)
    )

    val isChromatic = containerChroma >= GUARD_ACHROMATIC_CHROMA
    val contentLostIdentity = isChromatic && (
        contentHct[1] < GUARD_ACHROMATIC_CHROMA ||
            (isLight && (contentHct[2] > 60f || contentHct[2] < 15f)) ||
            (!isLight && contentHct[2] < 50f)
        )
    val safeContentHue = if (contentLostIdentity) containerHct[0] else contentHct[0]
    val safeContentTone = if (isLight) {
        contentHct[2].coerceIn(GUARD_LIGHT_CONTENT_MIN_TONE, GUARD_LIGHT_CONTENT_MAX_TONE)
    } else {
        contentHct[2].coerceIn(GUARD_DARK_CONTENT_MIN_TONE, GUARD_DARK_CONTENT_MAX_TONE)
    }
    val safeContentChroma = when {
        !isChromatic -> contentHct[1].coerceAtMost(GUARD_NEUTRAL_CONTENT_MAX_CHROMA)
        contentLostIdentity -> if (isLight) GUARD_LIGHT_CONTENT_DEFAULT_CHROMA else GUARD_DARK_CONTENT_DEFAULT_CHROMA
        else -> contentHct[1].coerceAtMost(
            if (isLight) GUARD_LIGHT_CONTENT_MAX_CHROMA else GUARD_DARK_CONTENT_MAX_CHROMA
        )
    }
    val safeContent = Color(
        ColorUtils.M3HCTToColor(safeContentHue, safeContentChroma, safeContentTone)
    )
    return safeContainer to safeContent
}

private const val GUARD_LIGHT_ON_SURFACE_MAX_TONE = 10f
private const val GUARD_LIGHT_ON_SURFACE_VARIANT_MIN_TONE = 38f
private const val GUARD_LIGHT_SURFACE_TONE_GAP = 24f
private const val GUARD_ACHROMATIC_CHROMA = 8f
internal const val GUARD_CONTAINER_MAX_CHROMA = 34f
private const val GUARD_LIGHT_CONTAINER_MIN_TONE = 82f
private const val GUARD_DARK_CONTAINER_MIN_TONE = 24f
private const val GUARD_DARK_CONTAINER_MAX_TONE = 34f
private const val GUARD_LIGHT_CONTENT_MIN_TONE = 26f
private const val GUARD_LIGHT_CONTENT_MAX_TONE = 34f
private const val GUARD_DARK_CONTENT_MIN_TONE = 86f
private const val GUARD_DARK_CONTENT_MAX_TONE = 94f
private const val GUARD_LIGHT_CONTENT_MAX_CHROMA = 48f
private const val GUARD_DARK_CONTENT_MAX_CHROMA = 32f
private const val GUARD_LIGHT_CONTENT_DEFAULT_CHROMA = 42f
private const val GUARD_DARK_CONTENT_DEFAULT_CHROMA = 26f
private const val GUARD_NEUTRAL_CONTENT_MAX_CHROMA = 4f

const val DisabledAlpha = 0.38f