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

package com.wanbaohe.selfielight.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInvertColors
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode
import com.wanbaohe.selfielight.R
import com.wanbaohe.selfielight.domain.SELFIE_LIGHT_PRESETS
import com.wanbaohe.selfielight.domain.SelfieLightPreset
import com.wanbaohe.selfielight.domain.SelfieLightSettings
import kotlin.math.roundToInt

private val RAINBOW_HUE_COLORS = listOf(
    Color(0xFFFF1E00),
    Color(0xFFFFE600),
    Color(0xFF00FF2A),
    Color(0xFF00EEFF),
    Color(0xFF003CFF),
    Color(0xFFFF00E6),
    Color(0xFFFF001E),
)

/**
 * 补光灯调光控制区：屏幕亮度滑块、柔和度（白光混入）滑块、彩虹色相滑块、常用预设色卡。
 */
@Composable
internal fun SelfieLightControlPanel(
    settings: SelfieLightSettings,
    contentColor: Color,
    isLightBackground: Boolean,
    onBrightnessChange: (Float) -> Unit,
    onSoftnessChange: (Float) -> Unit,
    onHueChange: (Float) -> Unit,
    onPresetSelected: (SelfieLightPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val pureHueColor = remember(settings.hue) {
        Color.hsv(hue = ((settings.hue % 360f) + 360f) % 360f, saturation = 1f, value = 1f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 屏幕亮度调节条
        val brightnessFraction = ((settings.brightness - 0.15f) / 0.85f).coerceIn(0f, 1f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineLightMode,
                contentDescription = stringResource(R.string.selfie_light_brightness),
                tint = contentColor.copy(alpha = 0.86f),
                modifier = Modifier.size(22.dp),
            )
            LightTrackSlider(
                fraction = brightnessFraction,
                onFractionChange = { onBrightnessChange(0.15f + it * 0.85f) },
                trackHeight = 5.dp,
                thumbSize = 24.dp,
                activeBrush = Brush.horizontalGradient(
                    listOf(contentColor.copy(alpha = 0.55f), contentColor.copy(alpha = 0.92f)),
                ),
                inactiveColor = contentColor.copy(alpha = 0.18f),
                thumbBorderColor = if (isLightBackground) Color(0x28000000) else Color(0x33FFFFFF),
                label = stringResource(R.string.selfie_light_brightness),
                modifier = Modifier.weight(1f),
            )
        }

        // 2. 柔和度（白光混入）调节条：左侧纯色氛围光 -> 右侧纯净柔白光
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineInvertColors,
                contentDescription = stringResource(R.string.selfie_light_softness),
                tint = contentColor.copy(alpha = 0.86f),
                modifier = Modifier.size(22.dp),
            )
            LightGradientSlider(
                fraction = settings.softness,
                onFractionChange = onSoftnessChange,
                brush = Brush.horizontalGradient(listOf(pureHueColor, Color.White)),
                trackHeight = 14.dp,
                thumbSize = 22.dp,
                borderColor = contentColor.copy(alpha = 0.22f),
                label = stringResource(R.string.selfie_light_softness),
                modifier = Modifier.weight(1f),
            )
        }

        // 3. 彩虹色相滑块
        LightGradientSlider(
            fraction = (settings.hue / 360f).coerceIn(0f, 1f),
            onFractionChange = { onHueChange(it * 360f) },
            brush = Brush.horizontalGradient(RAINBOW_HUE_COLORS),
            trackHeight = 20.dp,
            thumbSize = 24.dp,
            borderColor = if (isLightBackground) Color(0x22000000) else Color(0x33FFFFFF),
            label = stringResource(R.string.selfie_light_hue),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(2.dp))

        // 4. 8 组常用预设补光色卡
        PresetColorRow(
            settings = settings,
            isLightBackground = isLightBackground,
            onSelect = { preset ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPresetSelected(preset)
            },
        )
    }
}

/**
 * 面板展开 / 折叠圆形按钮。
 */
@Composable
internal fun CollapseToggleButton(
    expanded: Boolean,
    isLightBackground: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isLightBackground) Color(0xFF1F2026).copy(alpha = 0.12f) else Color.White
    val iconColor = if (isLightBackground) Color(0xFF1F2026) else Color(0xFF1F2026)

    Box(
        modifier = modifier
            .size(34.dp)
            .shadow(elevation = if (isLightBackground) 0.dp else 3.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (expanded) {
                Icons.Outlined.LineKeyboardArrowDown
            } else {
                Icons.Outlined.LineKeyboardArrowUp
            },
            contentDescription = stringResource(
                if (expanded) R.string.selfie_light_collapse_panel else R.string.selfie_light_expand_panel,
            ),
            tint = iconColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PresetColorRow(
    settings: SelfieLightSettings,
    isLightBackground: Boolean,
    onSelect: (SelfieLightPreset) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SELFIE_LIGHT_PRESETS.forEach { preset ->
            val isSelected = settings.matchesPreset(preset)
            val presetLabel = stringResource(preset.nameRes)
            val ringColor = when {
                isSelected && isLightBackground -> Color(0xFF1F2026)
                isSelected -> Color.White
                isLightBackground -> Color(0x30000000)
                else -> Color(0xCCFFFFFF)
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .semantics {
                        contentDescription = presetLabel
                        selected = isSelected
                    }
                    .clip(CircleShape)
                    .border(
                        width = if (isSelected) 2.5.dp else 1.5.dp,
                        color = ringColor,
                        shape = CircleShape,
                    )
                    .padding(if (isSelected) 3.dp else 1.5.dp)
                    .clip(CircleShape)
                    .background(preset.color)
                    .clickable(
                        role = Role.RadioButton,
                        onClick = { onSelect(preset) },
                    ),
            )
        }
    }
}

@Composable
private fun LightTrackSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    trackHeight: Dp,
    thumbSize: Dp,
    activeBrush: Brush,
    inactiveColor: Color,
    thumbBorderColor: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onFractionChange)
    val density = LocalDensity.current
    val clamped = fraction.coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val usableWidthPx = (trackWidthPx - thumbSizePx).coerceAtLeast(1f)
        val thumbOffsetPx = (clamped * usableWidthPx).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(usableWidthPx, thumbSizePx) {
                    detectTapGestures { offset ->
                        val next = ((offset.x - thumbSizePx / 2f) / usableWidthPx).coerceIn(0f, 1f)
                        latestOnChange(next)
                    }
                }
                .pointerInput(usableWidthPx, thumbSizePx) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val next = ((change.position.x - thumbSizePx / 2f) / usableWidthPx).coerceIn(0f, 1f)
                        latestOnChange(next)
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(inactiveColor),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped.coerceAtLeast(0.02f))
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(activeBrush),
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .size(thumbSize)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, thumbBorderColor, CircleShape),
            )
        }
    }
}

@Composable
private fun LightGradientSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    brush: Brush,
    trackHeight: Dp,
    thumbSize: Dp,
    borderColor: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    val latestOnChange by rememberUpdatedState(onFractionChange)
    val density = LocalDensity.current
    val clamped = fraction.coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val usableWidthPx = (trackWidthPx - thumbSizePx).coerceAtLeast(1f)
        val thumbOffsetPx = (clamped * usableWidthPx).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(usableWidthPx, thumbSizePx) {
                    detectTapGestures { offset ->
                        val next = ((offset.x - thumbSizePx / 2f) / usableWidthPx).coerceIn(0f, 1f)
                        latestOnChange(next)
                    }
                }
                .pointerInput(usableWidthPx, thumbSizePx) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val next = ((change.position.x - thumbSizePx / 2f) / usableWidthPx).coerceIn(0f, 1f)
                        latestOnChange(next)
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(trackHeight / 2))
                    .background(brush)
                    .border(1.dp, borderColor, RoundedCornerShape(trackHeight / 2)),
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .size(thumbSize)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, Color(0x33000000), CircleShape),
            )
        }
    }
}
