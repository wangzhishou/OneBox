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
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SelectableChipElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 毛玻璃风格 InputChip —— 供可关闭标签、系统提示词芯片、附件标签等场景使用。
 *
 * - **Glassmorphism 开启** → 玻璃容器 + 按压形变 + 禁用态降暗
 * - **Glassmorphism 关闭** → 退化为标准 M3 [InputChip] + 同覆盖率平涂底色
 */
@Composable
fun GlassInputChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    avatar: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    shape: Shape = OneBoxDesignSystem.chipShape,
    pressedShape: Shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
    colors: SelectableChipColors = InputChipDefaults.inputChipColors(),
    elevation: SelectableChipElevation? = InputChipDefaults.inputChipElevation(),
    @Suppress("UNUSED_PARAMETER")
    border: BorderStroke? = InputChipDefaults.inputChipBorder(
        enabled = enabled,
        selected = selected,
    ),
    interactionSource: MutableInteractionSource? = null,
    style: GlassStyle = GlassStyle.Regular,
    glassBorderWidth: Dp = 0.9.dp,
    glassContainerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    glassSelectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val settingsState = LocalSettingsState.current
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val animatedShape = shapeByInteraction(
        shape = shape,
        pressedShape = pressedShape,
        interactionSource = resolvedInteractionSource,
        enabled = enabled,
    )
    val resolvedSelectedGlassColor = TonalCardPaletteDefaults.tonedContainer(glassSelectedContainerColor)
    val tonedSelectedContent = TonalCardPaletteDefaults.tonedContent(glassSelectedContainerColor)
    val materialColors = InputChipDefaults.inputChipColors()
    val schemeOnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val alignedSelectedLabelColor = if (
        colors.selectedLabelColor == materialColors.selectedLabelColor ||
        colors.selectedLabelColor == schemeOnPrimaryContainer
    ) tonedSelectedContent else colors.selectedLabelColor
    val alignedSelectedLeadingIconColor = if (
        colors.selectedLeadingIconColor == materialColors.selectedLeadingIconColor ||
        colors.selectedLeadingIconColor == schemeOnPrimaryContainer
    ) tonedSelectedContent else colors.selectedLeadingIconColor
    val alignedSelectedTrailingIconColor = if (
        colors.selectedTrailingIconColor == materialColors.selectedTrailingIconColor ||
        colors.selectedTrailingIconColor == schemeOnPrimaryContainer
    ) tonedSelectedContent else colors.selectedTrailingIconColor

    LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
        if (!settingsState.isGlassAlphaEnabled) {
            InputChip(
                selected = selected,
                onClick = onClick,
                label = label,
                modifier = modifier,
                enabled = enabled,
                leadingIcon = leadingIcon,
                avatar = avatar,
                trailingIcon = trailingIcon,
                shape = animatedShape,
                colors = colors.copy(
                    containerColor = flatGlassContainerColor(
                        color = glassContainerColor,
                        style = style,
                        backgroundAlpha = glassSelectionBackgroundAlpha(style, selected = false),
                    ),
                    selectedContainerColor = flatGlassContainerColor(
                        color = resolvedSelectedGlassColor,
                        style = style,
                        backgroundAlpha = glassSelectionBackgroundAlpha(style, selected = true),
                    ),
                    selectedLabelColor = alignedSelectedLabelColor,
                    selectedLeadingIconColor = alignedSelectedLeadingIconColor,
                    selectedTrailingIconColor = alignedSelectedTrailingIconColor,
                ),
                elevation = elevation,
                border = null,
                interactionSource = resolvedInteractionSource,
            )
        } else {
            val containerColor = if (selected) resolvedSelectedGlassColor else glassContainerColor
            InputChip(
                selected = selected,
                onClick = onClick,
                label = label,
                modifier = modifier.glassSelectionBackground(
                    selected = selected,
                    style = style,
                    shape = animatedShape,
                    color = containerColor,
                    borderWidth = glassBorderWidth,
                    enabled = enabled,
                ),
                enabled = enabled,
                leadingIcon = leadingIcon,
                avatar = avatar,
                trailingIcon = trailingIcon,
                shape = animatedShape,
                colors = colors.copy(
                    containerColor = Color.Transparent,
                    selectedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    disabledSelectedContainerColor = Color.Transparent,
                    selectedLabelColor = alignedSelectedLabelColor,
                    selectedLeadingIconColor = alignedSelectedLeadingIconColor,
                    selectedTrailingIconColor = alignedSelectedTrailingIconColor,
                ),
                elevation = elevation,
                border = null,
                interactionSource = resolvedInteractionSource,
            )
        }
    }
}
