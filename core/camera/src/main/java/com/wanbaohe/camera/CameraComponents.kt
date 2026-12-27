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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.camera

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

internal val CameraHudContainerColor: Color = Color(0xFF151519)

@Composable
internal fun CameraCapsule(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.None,
        shape = CircleShape,
        color = CameraHudContainerColor,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

@Composable
internal fun CameraHudIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    withDarkDisc: Boolean = false,
    iconSize: Dp = 22.dp,
    iconModifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .then(
                if (withDarkDisc) Modifier.background(CameraHudContainerColor, CircleShape)
                else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        SoundEffectOnInteraction(enabled = false) {
            GlassIconButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .size(48.dp)
                    .semantics(mergeDescendants = true) { this.contentDescription = contentDescription },
                showBackground = false,
                shape = CircleShape,
                style = GlassStyle.Transparent,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                ),
                glassBorderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
                    modifier = iconModifier.size(iconSize),
                )
            }
        }
        if (active && enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 1.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
internal fun CameraRatioCapsule(
    selected: CameraAspectRatio,
    enabled: Boolean,
    onSelected: (CameraAspectRatio) -> Unit,
    onSoundTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ratios = remember {
        listOf(
            CameraAspectRatio.ORIGINAL,
            CameraAspectRatio.FULL_SCREEN,
            CameraAspectRatio.RATIO_4_3,
            CameraAspectRatio.RATIO_1_1,
            CameraAspectRatio.RATIO_16_9,
        )
    }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        CameraCapsule {
            SoundEffectOnInteraction(enabled = false) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                ratios.forEach { ratio ->
                    val isSelected = selected == ratio
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(durationMillis = 180),
                        label = "ratioBg",
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White,
                        animationSpec = tween(durationMillis = 180),
                        label = "ratioText",
                    )
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .widthIn(min = 42.dp)
                            .clip(CircleShape)
                            .background(bgColor, CircleShape)
                            .clickable(enabled = enabled) {
                                if (!isSelected) {
                                    onSoundTick()
                                    onSelected(ratio)
                                }
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(ratio.selectorLabelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
internal fun CameraShutterButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
) {
    val description = stringResource(R.string.camera_optics_shutter)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val outerScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "shutterOuter",
    )
    val innerScale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "shutterInner",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "shutterGlow",
    )
    val accent = MaterialTheme.colorScheme.primary

    SoundEffectOnInteraction(enabled = false) {
        Box(
            modifier = modifier
                .size(size)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    role = Role.Button
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = outerScale
                        scaleY = outerScale
                    },
            ) {
                val w = this.size.width
                val ringWidth = w * 0.038f
                val outerRadius = w / 2f - ringWidth
                drawCircle(
                    color = Color.White.copy(alpha = if (enabled) 0.95f else 0.4f),
                    radius = outerRadius,
                    style = Stroke(width = ringWidth),
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (enabled) 1f else 0.5f),
                    radius = w * 0.39f * innerScale,
                )
                if (glowAlpha > 0.01f) {
                    drawCircle(
                        color = accent,
                        radius = w * 0.44f,
                        alpha = glowAlpha,
                        style = Stroke(width = ringWidth * 0.7f, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CameraViewfinderOverlay(
    showGrid: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxSize()) {
        if (showGrid) {
            val gridColor = Color.White.copy(alpha = 0.32f)
            val stroke = 1.dp.toPx()
            val w = size.width
            val h = size.height
            drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
            drawLine(gridColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), stroke)
            drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
            drawLine(gridColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), stroke)
        }

        val inset = 14.dp.toPx()
        val arm = 24.dp.toPx()
        val strokeWidth = 2.5.dp.toPx()
        val w = size.width
        val h = size.height
        val corners = listOf(
            Triple(Offset(inset, inset + arm), Offset(inset, inset), Offset(inset + arm, inset)),
            Triple(Offset(w - inset - arm, inset), Offset(w - inset, inset), Offset(w - inset, inset + arm)),
            Triple(Offset(inset, h - inset - arm), Offset(inset, h - inset), Offset(inset + arm, h - inset)),
            Triple(
                Offset(w - inset - arm, h - inset),
                Offset(w - inset, h - inset),
                Offset(w - inset, h - inset - arm),
            ),
        )
        corners.forEach { (start, corner, end) ->
            drawLine(Color.Black.copy(alpha = 0.35f), start, corner, strokeWidth * 2.2f, StrokeCap.Round)
            drawLine(Color.Black.copy(alpha = 0.35f), corner, end, strokeWidth * 2.2f, StrokeCap.Round)
            drawLine(accent, start, corner, strokeWidth, StrokeCap.Round)
            drawLine(accent, corner, end, strokeWidth, StrokeCap.Round)
        }
    }
}

internal val CameraAspectRatio.selectorLabelRes: Int
    get() = when (this) {
        CameraAspectRatio.FULL_SCREEN -> R.string.camera_optics_ratio_full
        else -> labelRes
    }

internal val CameraAspectRatio.labelRes: Int
    get() = when (this) {
        CameraAspectRatio.ORIGINAL -> R.string.camera_optics_ratio_original
        CameraAspectRatio.FULL_SCREEN -> R.string.camera_optics_ratio_fullscreen
        CameraAspectRatio.FREE -> R.string.camera_optics_ratio_free
        CameraAspectRatio.RATIO_4_3 -> R.string.camera_optics_ratio_4_3
        CameraAspectRatio.RATIO_1_1 -> R.string.camera_optics_ratio_1_1
        CameraAspectRatio.RATIO_16_9 -> R.string.camera_optics_ratio_16_9
        CameraAspectRatio.RATIO_9_16 -> R.string.camera_optics_ratio_9_16
    }
