/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.shifenmiao.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf


internal val LocalAppDimens = compositionLocalOf {
    normalDimensions
}

internal val LocalAppUiProfile = compositionLocalOf {
    AppUiProfile.Default
}

object AppTheme {
    val dimens: Dimensions
        @Composable
        get() = LocalAppDimens.current

    val uiProfile: AppUiProfile
        @Composable
        get() = LocalAppUiProfile.current

    val colors: AppColors
        @Composable
        get() = LocalAppColors.current

    val typography: AppTypography
        @Composable
        get() = LocalAppTypography.current

    val shapes: AppShapes
        @Composable
        get() = LocalAppShapes.current


    @Deprecated(
        message = "非响应式全局可变字段，请改用 MaterialTheme.colorScheme",
    )
    var colorScheme: ColorScheme = lightColorScheme()

    @Deprecated(
        message = "非响应式全局可变字段，请改用 LocalSettingsState.current.isNightMode",
    )
    var isDarkTheme: Boolean = false

    @Deprecated(
        message = "非响应式全局可变字段，请改用 LocalDensity.current.fontScale",
    )
    var fontScale: Float = 1f
}


