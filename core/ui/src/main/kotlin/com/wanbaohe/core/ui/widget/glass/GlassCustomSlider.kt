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

import androidx.annotation.IntRange
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.roundToInt
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.sliders.custom_slider.CustomRangeSliderState
import com.wanbaohe.core.ui.widget.sliders.custom_slider.CustomSlider
import com.wanbaohe.core.ui.widget.sliders.custom_slider.CustomSliderColors
import com.wanbaohe.core.ui.widget.sliders.custom_slider.CustomSliderDefaults
import com.wanbaohe.core.ui.widget.sliders.custom_slider.CustomSliderState

/**
 * 毛玻璃风格的横向内填液面胶囊滑杆，基于 [CustomSlider]。
 *
 * 与 [GlassSwitch]（`32.dp`）和 [GlassSegmentedButtonRow] 共享同一套容器色与玻璃材质：
 * - 外层 `32.dp` 胶囊底槽走中性 `surfaceContainer` 玻璃底；
 * - 激活段以 `primaryContainer` 液面从左平推，外层胶囊统一裁切，零投影、零外叠圆球脏边；
 * - 液面边缘内侧嵌入极细圆角竖条手柄，按住/拖动时弹性加长并提亮。
 */
@Composable
fun GlassCustomSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    @IntRange(from = 0)
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: CustomSliderColors = GlassCustomSliderDefaults.colors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    trackStyle: GlassStyle = GlassStyle.Regular,
    activeTrackStyle: GlassStyle = GlassStyle.Regular,
    thumbStyle: GlassStyle = GlassStyle.Regular,
    trackGlassColor: Color = Color.Unspecified,
    activeTrackGlassColor: Color = Color.Unspecified,
    thumbGlassColor: Color = Color.Unspecified,
    glassBorderWidth: Dp = 0.dp,
    trackHeight: Dp = GlassCustomSliderDefaults.TrackHeight,
    thumbSize: DpSize = GlassCustomSliderDefaults.ThumbSize,
) {
    GlassCustomSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        steps = steps,
        thumb = {
            GlassCustomSliderDefaults.Thumb(
                interactionSource = interactionSource,
                colors = colors,
                enabled = enabled,
                style = thumbStyle,
                glassColor = thumbGlassColor,
                thumbSize = thumbSize,
            )
        },
        track = { sliderState ->
            GlassCustomSliderDefaults.Track(
                sliderState = sliderState,
                colors = colors,
                enabled = enabled,
                trackStyle = trackStyle,
                activeTrackStyle = activeTrackStyle,
                trackGlassColor = trackGlassColor,
                activeTrackGlassColor = activeTrackGlassColor,
                thumbGlassColor = thumbGlassColor,
                glassBorderWidth = glassBorderWidth,
                trackHeight = trackHeight,
                edgeInset = thumbSize.width / 2 + GlassCustomSliderDefaults.TrackEdgeSpacing,
                interactionSource = interactionSource,
            )
        },
        valueRange = valueRange,
    )
}

@Composable
fun GlassCustomSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: CustomSliderColors = GlassCustomSliderDefaults.colors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    @IntRange(from = 0)
    steps: Int = 0,
    thumb: @Composable (CustomSliderState) -> Unit,
    track: @Composable (CustomSliderState) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
) {
    val state = remember(steps, valueRange) {
        CustomSliderState(
            value = value,
            steps = steps,
            valueRange = valueRange,
        )
    }

    val haptic = LocalHapticFeedback.current
    val lastStepIndexState = remember(steps, valueRange) {
        mutableStateOf(Int.MIN_VALUE)
    }

    state.onValueChangeFinished = onValueChangeFinished
    state.onValueChange = { newVal ->
        if (steps > 0) {
            val stepFraction = 1f / (steps + 1)
            val newStepIndex =
                ((newVal - valueRange.start) / (valueRange.endInclusive - valueRange.start) / stepFraction).toInt()
            if (newStepIndex != lastStepIndexState.value) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                lastStepIndexState.value = newStepIndex
            }
        }
        onValueChange(newVal)
    }
    state.value = value

    GlassCustomSlider(
        state = state,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
        thumb = thumb,
        track = track,
    )
}

@Composable
fun GlassCustomSlider(
    state: CustomSliderState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CustomSliderColors = GlassCustomSliderDefaults.colors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    thumb: @Composable (CustomSliderState) -> Unit = {
        GlassCustomSliderDefaults.Thumb(
            interactionSource = interactionSource,
            colors = colors,
            enabled = enabled,
        )
    },
    track: @Composable (CustomSliderState) -> Unit = { sliderState ->
        GlassCustomSliderDefaults.Track(
            sliderState = sliderState,
            colors = colors,
            enabled = enabled,
            interactionSource = interactionSource,
        )
    },
) {
    CustomSlider(
        state = state,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
        thumb = thumb,
        track = track,
    )
}

@Stable
object GlassCustomSliderDefaults {
    /** 与 [GlassSwitch] 高度（32.dp）完全齐平，利落克制。 */
    val TrackHeight: Dp = 32.dp

    /**
     * 透明触控占位滑块：视觉手柄直接绘制在液面胶囊内部，
     * 这里保持极窄宽度使触控行程覆盖整条胶囊。
     */
    val ThumbSize: DpSize = DpSize(4.dp, TrackHeight)

    val TrackShape: Shape = ThemeCorners(percent = 50)
    val TrackEdgeSpacing: Dp = 0.dp

    /**
     * 密集刻度抽稀步长（超过 [TickDecimationThreshold] 个刻度时每隔 [TickStride] 个绘制一次）。
     */
    const val TickStride: Int = 10
    private const val TickDecimationThreshold: Int = 15

    private val HandleRestWidth: Dp = 3.dp
    private val HandlePressedWidth: Dp = 3.5.dp
    private val HandleRestHeight: Dp = 14.dp
    private val HandlePressedHeight: Dp = 18.dp
    private val HandleEdgeMargin: Dp = 8.dp
    private val HandleCapMargin: Dp = 10.dp

    @Composable
    fun colors(): CustomSliderColors {
        val scheme = MaterialTheme.colorScheme
        val activeContainer = TonalCardPaletteDefaults.tonedContainer(scheme.primaryContainer)
        val activeContent = TonalCardPaletteDefaults.tonedContent(scheme.primaryContainer)
        return CustomSliderDefaults.colors(
            thumbColor = activeContent,
            activeTrackColor = activeContainer,
            activeTickColor = activeContent.copy(alpha = 0.28f),
            inactiveTrackColor = scheme.surfaceContainer,
            inactiveTickColor = scheme.onSurfaceVariant.copy(alpha = 0.24f),
            disabledThumbColor = scheme.onSurface.copy(alpha = 0.26f),
            disabledActiveTrackColor = activeContainer,
            disabledActiveTickColor = scheme.onSurface.copy(alpha = 0.16f),
            disabledInactiveTrackColor = scheme.surfaceContainer,
            disabledInactiveTickColor = scheme.onSurface.copy(alpha = 0.12f),
        )
    }

    /**
     * 内填液面胶囊形态下不再额外叠画外凸圆球，保留无视觉占位供 [CustomSlider] 测量布局。
     */
    @Composable
    fun Thumb(
        @Suppress("UNUSED_PARAMETER")
        interactionSource: MutableInteractionSource,
        modifier: Modifier = Modifier,
        @Suppress("UNUSED_PARAMETER")
        colors: CustomSliderColors = colors(),
        @Suppress("UNUSED_PARAMETER")
        enabled: Boolean = true,
        @Suppress("UNUSED_PARAMETER")
        style: GlassStyle = GlassStyle.Regular,
        @Suppress("UNUSED_PARAMETER")
        glassColor: Color = Color.Unspecified,
        thumbSize: DpSize = ThumbSize,
    ) {
        Spacer(modifier = modifier.size(thumbSize))
    }

    @Composable
    fun Track(
        sliderState: CustomSliderState,
        modifier: Modifier = Modifier,
        colors: CustomSliderColors = colors(),
        enabled: Boolean = true,
        trackStyle: GlassStyle = GlassStyle.Regular,
        activeTrackStyle: GlassStyle = GlassStyle.Regular,
        trackGlassColor: Color = Color.Unspecified,
        activeTrackGlassColor: Color = Color.Unspecified,
        thumbGlassColor: Color = Color.Unspecified,
        glassBorderWidth: Dp = 0.dp,
        trackHeight: Dp = TrackHeight,
        shape: Shape = TrackShape,
        edgeInset: Dp = ThumbSize.width / 2 + TrackEdgeSpacing,
        interactionSource: MutableInteractionSource? = null,
    ) {
        val inactiveTickColor = colors.tickColor(enabled = enabled, active = false)
        val activeTickColor = colors.tickColor(enabled = enabled, active = true)
        val inactiveColor = trackGlassColor.takeUnless { it == Color.Unspecified }
            ?: colors.trackColor(enabled = enabled, active = false)
        val activeColor = activeTrackGlassColor.takeUnless { it == Color.Unspecified }
            ?: colors.trackColor(enabled = enabled, active = true)
        val handleActiveColor = thumbGlassColor.takeUnless { it == Color.Unspecified }
            ?: colors.thumbColor(enabled)
        val handleEmptyColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(
            alpha = if (enabled) 0.36f else 0.20f,
        )

        val isPressed = interactionSource?.collectIsPressedAsState()?.value == true
        val isDragged = interactionSource?.collectIsDraggedAsState()?.value == true
        val isActive = enabled && (isPressed || isDragged)
        val pressProgress by animateFloatAsState(
            targetValue = if (isActive) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "glassSliderHandlePress",
        )

        val fraction = sliderState.coercedValueAsFraction.coerceIn(0f, 1f)
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val tickFractions = sliderState.tickFractions
        val stride = if (tickFractions.size > TickDecimationThreshold) TickStride else 1

        TrackLayout(
            modifier = modifier,
            enabled = enabled,
            height = trackHeight,
            shape = shape,
            inactiveGlass = inactiveColor,
            trackStyle = trackStyle,
            glassBorderWidth = glassBorderWidth,
            edgeInset = edgeInset,
            activeStartFraction = 0f,
            activeEndFraction = fraction,
            activeGlass = activeColor,
            activeTrackStyle = activeTrackStyle,
        ) {
            val fillEdgeX = if (isRtl) size.width * (1f - fraction) else size.width * fraction
            val capMarginPx = HandleCapMargin.toPx().coerceAtMost(size.width / 2f)
            val edgeMarginPx = HandleEdgeMargin.toPx()
            val handleCenterX = if (isRtl) {
                (fillEdgeX + edgeMarginPx).coerceIn(capMarginPx, (size.width - capMarginPx).coerceAtLeast(capMarginPx))
            } else {
                (fillEdgeX - edgeMarginPx).coerceIn(capMarginPx, (size.width - capMarginPx).coerceAtLeast(capMarginPx))
            }

            // 离散刻度点（跳过首尾端点，避让手柄附近）
            val tickRadiusPx = 1.5.dp.toPx()
            val handleClearancePx = 9.dp.toPx()
            val lastTickIndex = tickFractions.lastIndex
            tickFractions.forEachIndexed { index, tickFraction ->
                if (index == 0 || index == lastTickIndex) return@forEachIndexed
                if (index % stride != 0) return@forEachIndexed
                val visualFraction = if (isRtl) 1f - tickFraction else tickFraction
                val x = size.width * visualFraction
                if (abs(x - handleCenterX) < handleClearancePx) return@forEachIndexed
                val isActiveTick = if (isRtl) x >= fillEdgeX else x <= fillEdgeX
                drawCircle(
                    color = if (isActiveTick) activeTickColor else inactiveTickColor,
                    center = Offset(x, center.y),
                    radius = tickRadiusPx,
                )
            }

            // 内嵌柔细竖条手柄
            val isInsideFill = if (isRtl) {
                handleCenterX >= fillEdgeX && fraction > 0.04f
            } else {
                handleCenterX <= fillEdgeX && fraction > 0.04f
            }
            val baseHandleColor = if (isInsideFill) {
                handleActiveColor.copy(alpha = if (enabled) lerp(0.48f, 0.88f, pressProgress) else 0.24f)
            } else {
                lerp(handleEmptyColor, handleActiveColor.copy(alpha = 0.72f), pressProgress)
            }
            drawHandleBar(
                centerX = handleCenterX,
                color = baseHandleColor,
                pressProgress = pressProgress,
            )
        }
    }

    @Composable
    fun Track(
        rangeSliderState: CustomRangeSliderState,
        modifier: Modifier = Modifier,
        colors: CustomSliderColors = colors(),
        enabled: Boolean = true,
        trackStyle: GlassStyle = GlassStyle.Regular,
        activeTrackStyle: GlassStyle = GlassStyle.Regular,
        trackGlassColor: Color = Color.Unspecified,
        activeTrackGlassColor: Color = Color.Unspecified,
        thumbGlassColor: Color = Color.Unspecified,
        glassBorderWidth: Dp = 0.dp,
        trackHeight: Dp = TrackHeight,
        shape: Shape = TrackShape,
        edgeInset: Dp = ThumbSize.width / 2 + TrackEdgeSpacing,
        startInteractionSource: MutableInteractionSource? = null,
        endInteractionSource: MutableInteractionSource? = null,
    ) {
        val inactiveTickColor = colors.tickColor(enabled = enabled, active = false)
        val activeTickColor = colors.tickColor(enabled = enabled, active = true)
        val inactiveColor = trackGlassColor.takeUnless { it == Color.Unspecified }
            ?: colors.trackColor(enabled = enabled, active = false)
        val activeColor = activeTrackGlassColor.takeUnless { it == Color.Unspecified }
            ?: colors.trackColor(enabled = enabled, active = true)
        val handleActiveColor = thumbGlassColor.takeUnless { it == Color.Unspecified }
            ?: colors.thumbColor(enabled)

        val startActive = enabled && (
            startInteractionSource?.collectIsPressedAsState()?.value == true ||
                startInteractionSource?.collectIsDraggedAsState()?.value == true
            )
        val endActive = enabled && (
            endInteractionSource?.collectIsPressedAsState()?.value == true ||
                endInteractionSource?.collectIsDraggedAsState()?.value == true
            )
        val startPress by animateFloatAsState(
            targetValue = if (startActive) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "glassRangeSliderStartPress",
        )
        val endPress by animateFloatAsState(
            targetValue = if (endActive) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "glassRangeSliderEndPress",
        )

        val startFraction = rangeSliderState.coercedActiveRangeStartAsFraction.coerceIn(0f, 1f)
        val endFraction = rangeSliderState.coercedActiveRangeEndAsFraction.coerceIn(startFraction, 1f)
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val tickFractions = rangeSliderState.tickFractions
        val stride = if (tickFractions.size > TickDecimationThreshold) TickStride else 1

        TrackLayout(
            modifier = modifier,
            enabled = enabled,
            height = trackHeight,
            shape = shape,
            inactiveGlass = inactiveColor,
            trackStyle = trackStyle,
            glassBorderWidth = glassBorderWidth,
            edgeInset = edgeInset,
            activeStartFraction = startFraction,
            activeEndFraction = endFraction,
            activeGlass = activeColor,
            activeTrackStyle = activeTrackStyle,
        ) {
            val visualStart = if (isRtl) 1f - endFraction else startFraction
            val visualEnd = if (isRtl) 1f - startFraction else endFraction
            val startEdgeX = size.width * visualStart
            val endEdgeX = size.width * visualEnd
            val capMarginPx = HandleCapMargin.toPx().coerceAtMost(size.width / 2f)
            val edgeMarginPx = HandleEdgeMargin.toPx()
            val midX = (startEdgeX + endEdgeX) / 2f
            val minSeparation = 6.dp.toPx()

            val leftHandleX = (startEdgeX + edgeMarginPx)
                .coerceAtMost((midX - minSeparation / 2f).coerceAtLeast(capMarginPx))
                .coerceIn(capMarginPx, (size.width - capMarginPx).coerceAtLeast(capMarginPx))
            val rightHandleX = (endEdgeX - edgeMarginPx)
                .coerceAtLeast((midX + minSeparation / 2f).coerceAtMost((size.width - capMarginPx).coerceAtLeast(capMarginPx)))
                .coerceIn(capMarginPx, (size.width - capMarginPx).coerceAtLeast(capMarginPx))

            val tickRadiusPx = 1.5.dp.toPx()
            val handleClearancePx = 9.dp.toPx()
            val lastTickIndex = tickFractions.lastIndex
            tickFractions.forEachIndexed { index, tickFraction ->
                if (index == 0 || index == lastTickIndex) return@forEachIndexed
                if (index % stride != 0) return@forEachIndexed
                val visualFraction = if (isRtl) 1f - tickFraction else tickFraction
                val x = size.width * visualFraction
                if (abs(x - leftHandleX) < handleClearancePx || abs(x - rightHandleX) < handleClearancePx) {
                    return@forEachIndexed
                }
                val isActiveTick = x in startEdgeX..endEdgeX
                drawCircle(
                    color = if (isActiveTick) activeTickColor else inactiveTickColor,
                    center = Offset(x, center.y),
                    radius = tickRadiusPx,
                )
            }

            val leftPress = if (isRtl) endPress else startPress
            val rightPress = if (isRtl) startPress else endPress
            drawHandleBar(
                centerX = leftHandleX,
                color = handleActiveColor.copy(alpha = if (enabled) lerp(0.48f, 0.88f, leftPress) else 0.24f),
                pressProgress = leftPress,
            )
            drawHandleBar(
                centerX = rightHandleX,
                color = handleActiveColor.copy(alpha = if (enabled) lerp(0.48f, 0.88f, rightPress) else 0.24f),
                pressProgress = rightPress,
            )
        }
    }

    private fun DrawScope.drawHandleBar(
        centerX: Float,
        color: Color,
        pressProgress: Float,
    ) {
        val barWidthPx = lerp(HandleRestWidth, HandlePressedWidth, pressProgress).toPx()
        val barHeightPx = lerp(HandleRestHeight, HandlePressedHeight, pressProgress).toPx()
            .coerceAtMost(size.height * 0.68f)
        val radius = barWidthPx / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(
                x = centerX - barWidthPx / 2f,
                y = (size.height - barHeightPx) / 2f,
            ),
            size = Size(barWidthPx, barHeightPx),
            cornerRadius = CornerRadius(radius, radius),
        )
    }

    @Composable
    private fun TrackLayout(
        modifier: Modifier,
        enabled: Boolean,
        height: Dp,
        shape: Shape,
        inactiveGlass: Color,
        trackStyle: GlassStyle,
        glassBorderWidth: Dp,
        edgeInset: Dp,
        activeStartFraction: Float,
        activeEndFraction: Float,
        activeGlass: Color,
        activeTrackStyle: GlassStyle,
        overlay: DrawScope.() -> Unit,
    ) {
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val clampedStart = activeStartFraction.coerceIn(0f, 1f)
        val clampedEnd = activeEndFraction.coerceIn(clampedStart, 1f)
        val activeWidthFraction = (clampedEnd - clampedStart).coerceIn(0f, 1f)
        val visualStartFraction = if (isRtl) 1f - clampedEnd else clampedStart

        // 外层胶囊统一承担底槽玻璃、裁切与描边；内层激活液面平推并禁用二次液态采样和内影，
        // 保持与 GlassSwitch / GlassSegmentedButtonRow 同一色阶与极致扁平观感。
        Layout(
            modifier = modifier
                .fillMaxWidth()
                .height(height),
            content = {
                Layout(
                    modifier = Modifier
                        .glassSelectionBackground(
                            selected = false,
                            style = trackStyle,
                            shape = shape,
                            color = inactiveGlass,
                            borderWidth = glassBorderWidth,
                            enabled = enabled,
                        )
                        .clip(shape)
                        .drawWithContent {
                            drawContent()
                            overlay()
                        },
                    content = {
                        if (activeWidthFraction > 0.001f) {
                            Box(
                                modifier = Modifier.glassMaterial(
                                    style = activeTrackStyle,
                                    shape = RectangleShape,
                                    color = activeGlass,
                                    backgroundAlpha = glassSelectionBackgroundAlpha(
                                        style = activeTrackStyle,
                                        selected = true,
                                    ),
                                    borderWidth = 0.dp,
                                    isLiquid = false,
                                    blurRadius = 0.dp,
                                    isControl = true,
                                    enabled = enabled,
                                    showTopEdge = false,
                                    showBottomEdge = false,
                                ),
                            )
                        }
                    },
                ) { innerMeasurables, innerConstraints ->
                    val fullWidth = innerConstraints.maxWidth.coerceAtLeast(0)
                    val fullHeight = innerConstraints.maxHeight.coerceAtLeast(0)
                    val activePlaceableAndX = if (innerMeasurables.isNotEmpty() && activeWidthFraction > 0.001f) {
                        val startPx = (fullWidth * visualStartFraction).roundToInt()
                        val endPx = (fullWidth * (visualStartFraction + activeWidthFraction)).roundToInt()
                        val widthPx = (endPx - startPx).coerceIn(0, fullWidth)
                        if (widthPx > 0) {
                            innerMeasurables[0].measure(
                                Constraints.fixed(widthPx, fullHeight),
                            ) to startPx
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                    layout(fullWidth, fullHeight) {
                        activePlaceableAndX?.let { (placeable, x) ->
                            placeable.place(x, 0)
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val insetPx = edgeInset.roundToPx()
            val outerWidth = constraints.maxWidth.coerceAtLeast(0)
            val trackHeightPx = constraints.maxHeight.coerceAtLeast(0)
            val extendedWidth = (outerWidth + insetPx * 2).coerceAtLeast(0)

            val trackPlaceable = measurables[0].measure(
                Constraints.fixed(extendedWidth, trackHeightPx),
            )

            layout(outerWidth, trackHeightPx) {
                trackPlaceable.place(-insetPx, 0)
            }
        }
    }
}
