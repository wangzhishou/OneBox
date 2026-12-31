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
        ).withAppTitleScale()
            .withOpticalTracking(isDenseScript = language in DenseScriptLanguages)
            .withLocalizedLineHeight(language)
    }
}

/**
 * 全语言统一标题字阶校准：
 * - 页面主标题（TopAppBar / BaseScreen / TextLogo）统一走 `titleLargeEmphasized`，
 *   从 M3 默认 22sp（CJK 原 20sp）收一档至 18sp/24sp，并在全语言下将 title 强调字重统一锚定 SemiBold(600)，
 *   避免英文下 titleLargeEmphasized(Medium 500) 反比 titleMediumEmphasized(Bold 700) 更细的问题；
 * - 形成严格单调且清晰的四级标题阶梯：
 *   页面主标题 titleLargeEmphasized(18sp) > 弹层/弹窗/卡片标题 titleMediumEmphasized(16sp)
 *   > 分组小标题 titleSmallEmphasized(14sp) > 正文 bodyLarge/bodyMedium(16sp/14sp Regular)。
 */
private fun Typography.withAppTitleScale(): Typography = copy(
    titleLarge = titleLarge.copy(
        fontSize = AppTitleLargeSize,
        lineHeight = AppTitleLargeLineHeight,
    ),
    titleLargeEmphasized = titleLargeEmphasized.copy(
        fontSize = AppTitleLargeSize,
        lineHeight = AppTitleLargeLineHeight,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMediumEmphasized = titleMediumEmphasized.copy(
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmallEmphasized = titleSmallEmphasized.copy(
        fontWeight = FontWeight.SemiBold,
    ),
)

/**
 * 光学字距校准（借鉴 Deslopify 紧致排版美学）：
 * - M3 默认在 titleMedium (+0.15sp)、labelLarge (+0.1sp)、bodyLarge (+0.5sp) 偏松散；
 * - 英文/数字大标题与 UI 标签统一收紧负字距，提升现代紧凑感；
 * - 中日韩密集文字仅在大标题轻微收紧（-0.01em ~ -0.02em），正文与控件归零（0sp），避免挤字。
 */
private fun Typography.withOpticalTracking(isDenseScript: Boolean): Typography {
    val displayRatio = if (isDenseScript) -0.02f else -0.035f
    val headlineRatio = if (isDenseScript) -0.015f else -0.025f
    val titleLargeRatio = if (isDenseScript) -0.01f else -0.02f
    val uiLabelRatio = if (isDenseScript) 0f else -0.01f
    val bodyRatio = if (isDenseScript) 0f else -0.005f

    return copy(
        displayLarge = displayLarge.withTrackingRatio(displayRatio),
        displayMedium = displayMedium.withTrackingRatio(displayRatio),
        displaySmall = displaySmall.withTrackingRatio(displayRatio),
        headlineLarge = headlineLarge.withTrackingRatio(headlineRatio),
        headlineMedium = headlineMedium.withTrackingRatio(headlineRatio),
        headlineSmall = headlineSmall.withTrackingRatio(headlineRatio),
        titleLarge = titleLarge.withTrackingRatio(titleLargeRatio),
        titleMedium = titleMedium.withTrackingRatio(uiLabelRatio),
        titleSmall = titleSmall.withTrackingRatio(uiLabelRatio),
        bodyLarge = bodyLarge.withTrackingRatio(bodyRatio),
        bodyMedium = bodyMedium.withTrackingRatio(bodyRatio),
        labelLarge = labelLarge.withTrackingRatio(uiLabelRatio),
        displayLargeEmphasized = displayLargeEmphasized.withTrackingRatio(displayRatio),
        displayMediumEmphasized = displayMediumEmphasized.withTrackingRatio(displayRatio),
        displaySmallEmphasized = displaySmallEmphasized.withTrackingRatio(displayRatio),
        headlineLargeEmphasized = headlineLargeEmphasized.withTrackingRatio(headlineRatio),
        headlineMediumEmphasized = headlineMediumEmphasized.withTrackingRatio(headlineRatio),
        headlineSmallEmphasized = headlineSmallEmphasized.withTrackingRatio(headlineRatio),
        titleLargeEmphasized = titleLargeEmphasized.withTrackingRatio(titleLargeRatio),
        titleMediumEmphasized = titleMediumEmphasized.withTrackingRatio(uiLabelRatio),
        titleSmallEmphasized = titleSmallEmphasized.withTrackingRatio(uiLabelRatio),
        bodyLargeEmphasized = bodyLargeEmphasized.withTrackingRatio(bodyRatio),
        bodyMediumEmphasized = bodyMediumEmphasized.withTrackingRatio(bodyRatio),
        labelLargeEmphasized = labelLargeEmphasized.withTrackingRatio(uiLabelRatio),
    )
}

private fun TextStyle.withTrackingRatio(emRatio: Float): TextStyle = copy(
    letterSpacing = if (emRatio == 0f) 0.sp else (fontSize.value * emRatio).sp,
)

private fun Typography.withLocalizedLineHeight(language: String): Typography {
    if (language !in DenseScriptLanguages) return this

    return copy(
        displayLarge = displayLarge.withDenseScriptLineHeight(),
        displayMedium = displayMedium.withDenseScriptLineHeight(),
        displaySmall = displaySmall.withDenseScriptLineHeight(),
        headlineLarge = headlineLarge.withDenseScriptLineHeight(),
        headlineMedium = headlineMedium.withDenseScriptLineHeight(),
        headlineSmall = headlineSmall.withDenseScriptLineHeight(),
        titleLarge = titleLarge.withDenseScriptLineHeight(),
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
        titleLargeEmphasized = titleLargeEmphasized.withDenseScriptEmphasizedWeight().withDenseScriptLineHeight(),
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
 * M3 1.5 默认 display/headline/titleLarge/body 的 Emphasized 档位为 Medium(500)，
 * 而 titleMedium/titleSmall/label 的 Emphasized 档位为 Bold(700)；
 * 在 Android 默认中文字体（Noto Sans CJK）下 Medium(500) 易回落为 Regular(400)，
 * 导致大号标题反比小标题更细。全量强调档位统一锚定 SemiBold(600)，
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
private val AppTitleLargeSize = 18.sp
private val AppTitleLargeLineHeight = 24.sp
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
