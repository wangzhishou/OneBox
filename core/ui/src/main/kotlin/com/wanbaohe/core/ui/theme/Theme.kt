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
import com.t8rin.dynamic.theme.DynamicTheme
import com.t8rin.dynamic.theme.rememberDynamicThemeState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.rememberAppColorTuple
import com.shifenmiao.theme.AppAdaptiveProvider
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
                    MaterialExpressiveTheme(
                        colorScheme = colorScheme,
                        motionScheme = MotionScheme.expressive(),
                        shapes = modifiedShapes(),
                        content = content
                    )
                } else {
                    MaterialTheme(
                        motionScheme = CustomMotionScheme,
                        colorScheme = colorScheme,
                        shapes = modifiedShapes(),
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
        MeshGradientBackground {
            content()
        }
    }
}


@Composable
internal fun modifiedShapes(): Shapes {
    val shapes = MaterialTheme.shapes
    val shapesType = LocalSettingsState.current.shapesType

    val componentRadius = OneBoxDesignSystem.mediumRadius
    return remember(shapes, shapesType) {
        derivedStateOf {
            shapes.copy(
                extraSmall = AutoCornersShape(componentRadius, shapesType),
                small = AutoCornersShape(componentRadius, shapesType),
                medium = AutoCornersShape(componentRadius, shapesType),
                large = AutoCornersShape(componentRadius, shapesType),
                extraLarge = AutoCornersShape(
                    topStart = shapes.extraLarge.topStart,
                    topEnd = shapes.extraLarge.topEnd,
                    bottomEnd = shapes.extraLarge.bottomEnd,
                    bottomStart = shapes.extraLarge.bottomStart,
                    shapesType = shapesType
                ),
                largeIncreased = AutoCornersShape(componentRadius, shapesType),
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
    }.value
}

@Composable
internal fun modifiedColorScheme(): ColorScheme {
    val scheme = MaterialTheme.colorScheme

    return remember(scheme) {
        derivedStateOf {
            scheme.copy(
                errorContainer = scheme.errorContainer.blend(
                    color = scheme.primary,
                    fraction = 0.15f
                )
            )
        }
    }.value
}

const val DisabledAlpha = 0.38f