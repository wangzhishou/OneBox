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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


@Immutable
enum class GlassStyle(
    val backgroundAlpha: Float,
    val borderAlpha: Float,
    val tintAlpha: Float = 0.25f,
    val highlightAlpha: Float = 0.35f,
    val innerShadowAlpha: Float = 0.05f,
    val surfaceOverlayAlpha: Float = 0.03f,
) {
    Transparent(
        backgroundAlpha = 0f,
        borderAlpha = 0f,
        tintAlpha = 0f,
        highlightAlpha = 0f,
        innerShadowAlpha = 0f,
        surfaceOverlayAlpha = 0f,
    ),

    Thin(
        backgroundAlpha = 0.08f,
        borderAlpha = 0.38f,
        tintAlpha = 0.14f,
        highlightAlpha = 0.12f,
        innerShadowAlpha = 0.010f,
        surfaceOverlayAlpha = 0.010f,
    ),

    Regular(
        backgroundAlpha = 0.12f,
        borderAlpha = 0.44f,
        tintAlpha = 0.18f,
        highlightAlpha = 0.14f,
        innerShadowAlpha = 0.015f,
        surfaceOverlayAlpha = 0.012f,
    ),

    Medium(
        backgroundAlpha = 0.15f,
        borderAlpha = 0.50f,
        tintAlpha = 0.22f,
        highlightAlpha = 0.16f,
        innerShadowAlpha = 0.018f,
        surfaceOverlayAlpha = 0.014f,
    ),

    Thick(
        backgroundAlpha = 0.19f,
        borderAlpha = 0.58f,
        tintAlpha = 0.26f,
        highlightAlpha = 0.19f,
        innerShadowAlpha = 0.022f,
        surfaceOverlayAlpha = 0.016f,
    ),

    Dense(
        backgroundAlpha = 0.24f,
        borderAlpha = 0.64f,
        tintAlpha = 0.30f,
        highlightAlpha = 0.22f,
        innerShadowAlpha = 0.026f,
        surfaceOverlayAlpha = 0.018f,
    ),

    None(
        backgroundAlpha = 1f,
        borderAlpha = 1f,
        tintAlpha = 0f,
        highlightAlpha = 0f,
        innerShadowAlpha = 0f,
        surfaceOverlayAlpha = 0f,
    ),
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = Color.Unspecified,
    borderWidth: Dp = 0.9.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val settingsState = LocalSettingsState.current

    if (!settingsState.isGlassAlphaEnabled || style == GlassStyle.None) {
        // 与 GlassCard 同一条降级路径: 关玻璃时按容器色覆盖率平涂,不跟白霜。
        Box(
            modifier = modifier.glassFlatSurface(
                shape = shape,
                color = color,
                style = style,
            ),
            propagateMinConstraints = true,
            content = content,
        )
        return
    }

    Box(
        modifier = modifier.glassSimpleStyle(
            style = style,
            shape = shape,
            color = color,
            borderWidth = borderWidth,
        ),
        propagateMinConstraints = true,
        content = content,
    )
}

@Composable
fun GlassSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AutoCornersShape(OneBoxDesignSystem.mediumRadius),
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = GlassStyle.Regular,
    borderWidth: Dp = 0.9.dp,
    content: @Composable () -> Unit,
) {
    val settingsState = LocalSettingsState.current
    val glassTint = if (color == Color.Transparent) Color.Unspecified else color
    val resolvedShadowElevation =
        if (settingsState.drawContainerShadows) shadowElevation else 0.dp
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = resolvedInteractionSource,
        enabled = enabled,
    )

    if (!settingsState.isGlassAlphaEnabled || style == GlassStyle.None) {
        // 底色交给与 GlassCard 同一套平涂, Surface 自身透明。关玻璃不跟白霜。
        Surface(
            onClick = onClick,
            modifier = modifier.glassFlatSurface(
                shape = animatedShape,
                color = glassTint,
                style = style,
            ),
            enabled = enabled,
            shape = animatedShape,
            color = Color.Transparent,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            shadowElevation = resolvedShadowElevation,
            border = border,
            interactionSource = resolvedInteractionSource,
            content = content,
        )
        return
    }

    Surface(
        onClick = onClick,
        modifier = modifier.glassBackground(
            style = style,
            shape = animatedShape,
            color = glassTint,
            borderWidth = borderWidth,
        ),
        enabled = enabled,
        shape = animatedShape,
        color = Color.Transparent,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = 0.dp,
        border = border,
        interactionSource = resolvedInteractionSource,
        content = content,
    )
}

