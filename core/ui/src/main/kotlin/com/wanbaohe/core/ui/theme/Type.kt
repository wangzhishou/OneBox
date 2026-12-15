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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.settings.presentation.model.UiFontFamily

@Composable
fun rememberTypography(
    fontRes: UiFontFamily
): Typography {
    val language = LocalConfiguration.current.locales[0].language

    return remember(fontRes, language) {
        Typography(
            fontFamily = fontRes.fontFamily
        ).withLocalizedLineHeight(language)
    }
}

private fun Typography.withLocalizedLineHeight(language: String): Typography {
    if (language !in DenseScriptLanguages) return this

    return copy(
        displayLarge = displayLarge.withDenseScriptLineHeight(),
        displayMedium = displayMedium.withDenseScriptLineHeight(),
        displaySmall = displaySmall.withDenseScriptLineHeight(),
        headlineLarge = headlineLarge.withDenseScriptLineHeight(),
        headlineMedium = headlineMedium.withDenseScriptLineHeight(),
        headlineSmall = headlineSmall.withDenseScriptLineHeight(),
        titleLarge = titleLarge.withDenseScriptTitleScale().withDenseScriptLineHeight(),
        titleMedium = titleMedium.withDenseScriptLineHeight(),
        titleSmall = titleSmall.withDenseScriptLineHeight(),
        bodyLarge = bodyLarge.withDenseScriptLineHeight(),
        bodyMedium = bodyMedium.withDenseScriptLineHeight(),
        bodySmall = bodySmall.withDenseScriptLineHeight(),
        labelLarge = labelLarge.withDenseScriptLineHeight(),
        labelMedium = labelMedium.withDenseScriptLineHeight(),
        labelSmall = labelSmall.withDenseScriptLineHeight(),
        displayLargeEmphasized = displayLargeEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        displayMediumEmphasized = displayMediumEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        displaySmallEmphasized = displaySmallEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        headlineLargeEmphasized = headlineLargeEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        headlineMediumEmphasized = headlineMediumEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        headlineSmallEmphasized = headlineSmallEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        titleLargeEmphasized = titleLargeEmphasized.withDenseScriptTitleScale().withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        titleMediumEmphasized = titleMediumEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        titleSmallEmphasized = titleSmallEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        bodyLargeEmphasized = bodyLargeEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        bodyMediumEmphasized = bodyMediumEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        bodySmallEmphasized = bodySmallEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        labelLargeEmphasized = labelLargeEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        labelMediumEmphasized = labelMediumEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
        labelSmallEmphasized = labelSmallEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight()
    )
}

/**
 * M3 默认 titleLarge 为 22sp（面向拉丁字母 x-height）；中文等方块字满框率更高，
 * 校准至 20sp/26sp 行高（叠加密集脚本行高后 20sp/28sp）既能与 16sp 正文拉开 1.25× 清晰阶梯，
 * 又不会在分组标题或顶栏显得臃肿。
 */
private fun TextStyle.withDenseScriptTitleScale(): TextStyle = copy(
    fontSize = DenseScriptTitleLargeSize,
    lineHeight = DenseScriptTitleLargeLineHeight,
)

/**
 * M3 1.5 默认 display/headline/titleLarge/body 的 Emphasized 档位为 Medium(500)，
 * 而 titleMedium/titleSmall/label 的 Emphasized 档位为 Bold(700)；
 * 在 Android 默认中文字体（Noto Sans CJK）下 Medium(500) 易回落为 Regular(400)，
 * 导致 24sp 页标题比 14sp 小标题更细。全量强调档位统一锚定 SemiBold(600)，
 * 确保从 display 到 label 的字阶与字重严格单调递进。
 */
private fun TextStyle.withDenseScriptEmphasizedWeight(): TextStyle = copy(
    fontWeight = FontWeight.SemiBold,
)

private fun TextStyle.withDenseScriptLineHeight(): TextStyle = copy(
    lineHeight = (lineHeight.value + fontSize.value * DenseScriptLineHeightRatio).sp,
    lineHeightStyle = DenseScriptLineHeightStyle,
)

private val DenseScriptLanguages = setOf("zh", "ja", "ko")
private val DenseScriptTitleLargeSize = 20.sp
private val DenseScriptTitleLargeLineHeight = 26.sp
private const val DenseScriptLineHeightRatio = 0.1f
private val DenseScriptLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Proportional,
    trim = LineHeightStyle.Trim.None,
    mode = LineHeightStyle.Mode.PerLine,
)

@Composable
fun ProvideTypography(
    fontRes: UiFontFamily,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        typography = rememberTypography(fontRes),
        content = content
    )
}
