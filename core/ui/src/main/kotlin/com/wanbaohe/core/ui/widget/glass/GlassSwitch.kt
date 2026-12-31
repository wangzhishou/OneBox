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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 毛玻璃风格 Switch —— 两模式自动适配：
 *
 * 1. **Glassmorphism 开启** → 轨道用统一玻璃背景（支持 Liquid Glass 增强）
 * 2. **Glassmorphism 关闭** → 同覆盖率平涂轨道
 *
 * 轨道和滑块都不走 Material Switch 的固定胶囊：形状跟 [shape] / [ThemeCorners] 走，
 * 组件圆角缩到 0 时轨道和滑块一起变成矩形，100% 时仍是原来的胶囊和圆形滑块。
 * 尺寸与按下放大跟 Material Switch 一致（轨道 52×32 dp，滑块 16 / 24 / 28 dp）。
 *
 * 开启时滑块里放对勾。只有打开的开关保留一圈玻璃描边；关闭态靠一层薄玻璃底托住 thumb，
 * 不再画灰色硬边框，和分段按钮、玻璃卡片的未选中态口径一致。
 * 玻璃开启时取消最小交互尺寸，让玻璃背景和轨道区域对齐。
 *
 * @param style              毛玻璃浓度等级，默认 [GlassStyle.Regular]
 * @param shape              轨道形状，默认全圆角胶囊，会跟着组件圆角缩放
 * @param checkedGlassColor  选中时的玻璃底色
 * @param uncheckedGlassColor 未选中时的玻璃底色
 * @param glassBorderWidth   打开且可用时的玻璃描边宽度；关闭和禁用时固定为 0
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = AppTheme.colors.switchColors(),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = GlassStyle.Regular,
    shape: Shape = ThemeCorners(50),
    checkedGlassColor: Color = MaterialTheme.colorScheme.primaryContainer,
    uncheckedGlassColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    glassBorderWidth: Dp = 0.9.dp,
) {
    val settingsState = LocalSettingsState.current
    val resolvedThumb: @Composable () -> Unit = {
        if (thumbContent != null) {
            thumbContent()
        } else if (checked) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        }
    }
    // 描边只留给打开的开关；关闭态用薄玻璃底代替硬边框，跟分段按钮/卡片一致。
    val resolvedBorderWidth = if (enabled && checked) glassBorderWidth else 0.dp
    val checkedTrackAlpha = glassSelectionBackgroundAlpha(style, selected = true)
    // 没有边框后关闭态底色要略厚一点，否则 thumb 看着像悬空
    val uncheckedTrackAlpha = (glassSelectionBackgroundAlpha(style, selected = false) + 0.05f)
        .coerceAtMost(1f)
    val usesDefaultTrackColors = colors.checkedTrackColor == MaterialTheme.colorScheme.primaryContainer &&
        colors.uncheckedTrackColor == MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    val checkedTrackColor = if (usesDefaultTrackColors) {
        flatGlassContainerColor(
            color = checkedGlassColor,
            style = style,
            backgroundAlpha = checkedTrackAlpha,
        )
    } else {
        colors.checkedTrackColor
    }
    val uncheckedTrackColor = if (usesDefaultTrackColors) {
        flatGlassContainerColor(
            color = uncheckedGlassColor,
            style = style,
            backgroundAlpha = uncheckedTrackAlpha,
            isControl = true,
        )
    } else {
        colors.uncheckedTrackColor
    }

    val glassEnabled = settingsState.isGlassAlphaEnabled
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by resolvedInteraction.collectIsPressedAsState()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val targetThumbSize = when {
        enabled && pressed -> SwitchPressedThumb
        checked -> SwitchCheckedThumb
        else -> SwitchUncheckedThumb
    }
    val thumbSize = animateDpAsState(targetThumbSize, spatial)
    val targetOffset = when {
        enabled && pressed && checked -> SwitchCheckedOffset - SwitchPressOutset
        enabled && pressed -> SwitchPressOutset
        checked -> SwitchCheckedOffset
        else -> (SwitchTrackHeight - SwitchUncheckedThumb) / 2
    }
    val thumbOffset = animateDpAsState(targetOffset, spatial)
    val thumbColor = animateColorAsState(
        targetValue = when {
            !enabled && checked -> colors.disabledCheckedThumbColor
            !enabled -> colors.disabledUncheckedThumbColor
            checked -> colors.checkedThumbColor
            else -> colors.uncheckedThumbColor
        },
        animationSpec = effects,
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            !enabled && checked -> colors.disabledCheckedIconColor
            !enabled -> colors.disabledUncheckedIconColor
            checked -> colors.checkedIconColor
            else -> colors.uncheckedIconColor
        },
        animationSpec = effects,
    )
    val trackColor = animateColorAsState(
        targetValue = when {
            !enabled && checked -> colors.disabledCheckedTrackColor
            !enabled -> colors.disabledUncheckedTrackColor
            checked -> checkedTrackColor
            else -> uncheckedTrackColor
        },
        animationSpec = effects,
    )
    // 滑块原始形状是圆。ThemeCorners(50) 在 100% 时是圆，缩到 0 时是矩形。
    val thumbShape = ThemeCorners(50)
    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            onValueChange = onCheckedChange,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = resolvedInteraction,
            indication = ripple(bounded = false, radius = SwitchRippleRadius),
        )
    } else {
        Modifier
    }
    val trackModifier = if (glassEnabled) {
        Modifier.glassControlStyle(
            style = style,
            backgroundAlpha = if (checked) checkedTrackAlpha else uncheckedTrackAlpha,
            shape = shape,
            color = if (checked) checkedGlassColor else uncheckedGlassColor,
            borderWidth = resolvedBorderWidth,
            enabled = enabled,
        )
    } else {
        Modifier.clip(shape).drawBehind { drawRect(trackColor.value) }
    }

    Box(
        modifier
            .minimumInteractiveComponentSize()
            .then(toggleModifier)
            .wrapContentSize(Alignment.Center),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(SwitchTrackWidth, SwitchTrackHeight)
                .then(trackModifier),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(thumbOffset.value.roundToPx(), 0) }
                    .layout { measurable, _ ->
                        val sizePx = thumbSize.value.roundToPx().coerceAtLeast(0)
                        val placeable = measurable.measure(Constraints.fixed(sizePx, sizePx))
                        layout(sizePx, sizePx) {
                            placeable.place(0, 0)
                        }
                    }
                    .clip(thumbShape)
                    .drawBehind { drawRect(thumbColor.value) },
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    resolvedThumb()
                }
            }
        }
    }
}

private val SwitchTrackWidth = 52.dp
private val SwitchTrackHeight = 32.dp
private val SwitchCheckedThumb = 24.dp
private val SwitchUncheckedThumb = 16.dp
private val SwitchPressedThumb = 28.dp
private val SwitchPressOutset = 2.dp
private val SwitchThumbPadding = (SwitchTrackHeight - SwitchCheckedThumb) / 2
private val SwitchCheckedOffset = SwitchTrackWidth - SwitchCheckedThumb - SwitchThumbPadding
private val SwitchRippleRadius = 16.dp

