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

package com.wanbaohe.core.ui.widget.glass

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState

private fun Color.glassIndicatorColor(): Color = copy(alpha = alpha.coerceAtLeast(0.86f))

private fun Color.glassTrackColor(style: GlassStyle): Color =
    copy(alpha = maxOf(alpha, style.backgroundAlpha.coerceIn(0.24f, 0.52f)))

/**
 * 毛玻璃风格 CircularProgressIndicator —— 参数与 M3 [CircularProgressIndicator] 对齐。
 *
 * - **Glassmorphism 开启** → 进度色由 [color] 控制，背景轨道由 [trackColor] 与 [style] 浓度控制
 * - **Glassmorphism 关闭** → 退化为标准 M3 [CircularProgressIndicator]
 */
@Composable
fun GlassCircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.circularTrackColor,
    strokeWidth: Dp = ProgressIndicatorDefaults.CircularStrokeWidth,
    gapSize: Dp = ProgressIndicatorDefaults.CircularIndicatorTrackGapSize,
    style: GlassStyle = GlassStyle.Regular,
) {
    val settingsState = LocalSettingsState.current

    if (!settingsState.isGlassAlphaEnabled) {
        CircularProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = trackColor,
            strokeWidth = strokeWidth,
            gapSize = gapSize,
        )
        return
    }

    CircularProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color.glassIndicatorColor(),
        trackColor = trackColor.glassTrackColor(style),
        strokeWidth = strokeWidth,
        gapSize = gapSize,
    )
}

/**
 * Indeterminate 重载 —— 与 M3 [CircularProgressIndicator] 无参版本对齐。
 */
@Composable
fun GlassCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.circularTrackColor,
    strokeWidth: Dp = ProgressIndicatorDefaults.CircularStrokeWidth,
    gapSize: Dp = ProgressIndicatorDefaults.CircularIndicatorTrackGapSize,
    style: GlassStyle = GlassStyle.Regular,
) {
    val settingsState = LocalSettingsState.current

    if (!settingsState.isGlassAlphaEnabled) {
        CircularProgressIndicator(
            modifier = modifier,
            color = color,
            trackColor = trackColor,
            strokeWidth = strokeWidth,
            gapSize = gapSize,
        )
        return
    }

    CircularProgressIndicator(
        modifier = modifier,
        color = color.glassIndicatorColor(),
        trackColor = trackColor.glassTrackColor(style),
        strokeWidth = strokeWidth,
        gapSize = gapSize,
    )
}

/**
 * 毛玻璃风格 LinearProgressIndicator —— 参数与 M3 [LinearProgressIndicator] 对齐。
 */
@Composable
fun GlassLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
    strokeCap: androidx.compose.ui.graphics.StrokeCap = ProgressIndicatorDefaults.LinearStrokeCap,
    gapSize: Dp = ProgressIndicatorDefaults.LinearIndicatorTrackGapSize,
    drawStopIndicator: DrawScope.() -> Unit = {
        ProgressIndicatorDefaults.drawStopIndicator(
            drawScope = this,
            stopSize = ProgressIndicatorDefaults.LinearTrackStopIndicatorSize,
            color = color,
            strokeCap = strokeCap,
        )
    },
    style: GlassStyle = GlassStyle.Regular,
) {
    val settingsState = LocalSettingsState.current

    if (!settingsState.isGlassAlphaEnabled) {
        LinearProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = trackColor,
            strokeCap = strokeCap,
            gapSize = gapSize,
            drawStopIndicator = drawStopIndicator,
        )
        return
    }

    LinearProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color.glassIndicatorColor(),
        trackColor = trackColor.glassTrackColor(style),
        strokeCap = strokeCap,
        gapSize = gapSize,
        drawStopIndicator = drawStopIndicator,
    )
}

/**
 * Indeterminate 重载 —— 与 M3 [LinearProgressIndicator] 无参版本对齐。
 */
@Composable
fun GlassLinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
    strokeCap: androidx.compose.ui.graphics.StrokeCap = ProgressIndicatorDefaults.LinearStrokeCap,
    gapSize: Dp = ProgressIndicatorDefaults.LinearIndicatorTrackGapSize,
    style: GlassStyle = GlassStyle.Regular,
) {
    val settingsState = LocalSettingsState.current

    if (!settingsState.isGlassAlphaEnabled) {
        LinearProgressIndicator(
            modifier = modifier,
            color = color,
            trackColor = trackColor,
            strokeCap = strokeCap,
            gapSize = gapSize,
        )
        return
    }

    LinearProgressIndicator(
        modifier = modifier,
        color = color.glassIndicatorColor(),
        trackColor = trackColor.glassTrackColor(style),
        strokeCap = strokeCap,
        gapSize = gapSize,
    )
}

/** M3 1.5 Expressive 波浪环形进度条（Glass 配色适配）。 */
@Composable
fun GlassWavyCircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.circularTrackColor,
    style: GlassStyle = GlassStyle.Regular,
) {
    val isGlass = LocalSettingsState.current.isGlassAlphaEnabled
    CircularWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = if (isGlass) color.glassIndicatorColor() else color,
        trackColor = if (isGlass) trackColor.glassTrackColor(style) else trackColor,
    )
}

/** M3 1.5 Expressive 波浪环形不确定进度条（Glass 配色适配）。 */
@Composable
fun GlassWavyCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.circularIndeterminateTrackColor,
    style: GlassStyle = GlassStyle.Regular,
) {
    val isGlass = LocalSettingsState.current.isGlassAlphaEnabled
    CircularWavyProgressIndicator(
        modifier = modifier,
        color = if (isGlass) color.glassIndicatorColor() else color,
        trackColor = if (isGlass) trackColor.glassTrackColor(style) else trackColor,
    )
}

/** M3 1.5 Expressive 波浪线性进度条（Glass 配色适配）。 */
@Composable
fun GlassWavyLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
    style: GlassStyle = GlassStyle.Regular,
) {
    val isGlass = LocalSettingsState.current.isGlassAlphaEnabled
    LinearWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = if (isGlass) color.glassIndicatorColor() else color,
        trackColor = if (isGlass) trackColor.glassTrackColor(style) else trackColor,
    )
}

/** M3 1.5 Expressive 波浪线性不确定进度条（Glass 配色适配）。 */
@Composable
fun GlassWavyLinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
    style: GlassStyle = GlassStyle.Regular,
) {
    val isGlass = LocalSettingsState.current.isGlassAlphaEnabled
    LinearWavyProgressIndicator(
        modifier = modifier,
        color = if (isGlass) color.glassIndicatorColor() else color,
        trackColor = if (isGlass) trackColor.glassTrackColor(style) else trackColor,
    )
}

/** M3 1.5 Expressive 形变加载指示器（Glass 配色适配）。 */
@Composable
fun GlassLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val isGlass = LocalSettingsState.current.isGlassAlphaEnabled
    LoadingIndicator(
        modifier = modifier,
        color = if (isGlass) color.glassIndicatorColor() else color,
    )
}
