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
 */

package com.wanbaohe.imagestacking.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageStacking
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.wanbaohe.imagestacking.R as StackingR
import com.wanbaohe.imagestacking.domain.StackingMode
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


internal enum class StackingStartPreset(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val icon: ImageVector,
    val mode: StackingMode,
    val autoAlign: Boolean,
) {
    REMOVE_PASSERSBY(
        titleRes = StackingR.string.stacking_mode_remove_passersby,
        descRes = StackingR.string.stacking_mode_remove_passersby_desc,
        icon = CoreIcons.Outlined.LineMagic,
        mode = StackingMode.REMOVE_PASSERSBY,
        autoAlign = true,
    ),
    DENOISE(
        titleRes = StackingR.string.stacking_mode_denoise,
        descRes = StackingR.string.stacking_mode_denoise_desc,
        icon = CoreIcons.Outlined.LineBlurOn,
        mode = StackingMode.DENOISE_AVERAGE,
        autoAlign = true,
    ),
    LIGHT_TRAILS(
        titleRes = StackingR.string.stacking_mode_light_trails,
        descRes = StackingR.string.stacking_mode_light_trails_desc,
        icon = CoreIcons.Outlined.LineSunny,
        mode = StackingMode.LIGHT_TRAILS,
        autoAlign = true,
    ),
    CUSTOM(
        titleRes = StackingR.string.stacking_mode_custom,
        descRes = StackingR.string.stacking_mode_custom_desc,
        icon = CoreIcons.Outlined.LineImageStacking,
        mode = StackingMode.CUSTOM_LAYERS,
        autoAlign = false,
    ),
}

@Composable
internal fun StackingStartScreen(
    selectedPreset: StackingStartPreset,
    onSelect: (StackingStartPreset) -> Unit,
    onStart: (StackingStartPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Text(
            text = stringResource(StackingR.string.stacking_start_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(StackingR.string.stacking_start_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (maxWidth < 360.dp) 1 else 2
            val width = with(LocalDensity.current) {
                ((maxWidth.roundToPx() - 12.dp.roundToPx() * (columns - 1)) / columns).toDp()
            }
            // 卡片按最大内容等高：用实际卡片文字宽度测出最长标题/描述的行数，统一作为 minLines。
            val textMeasurer = rememberTextMeasurer()
            val textWidthPx = with(LocalDensity.current) { (width - 28.dp).toPx().roundToInt() }
            val layoutDirection = LocalLayoutDirection.current
            val titleStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            val descriptionStyle = MaterialTheme.typography.bodySmall
            val maxTitleLines = StackingStartPreset.entries.maxOf { preset ->
                textMeasurer.measure(
                    text = stringResource(preset.titleRes),
                    style = titleStyle,
                    layoutDirection = layoutDirection,
                    constraints = Constraints(maxWidth = textWidthPx),
                ).lineCount
            }
            val maxDescriptionLines = StackingStartPreset.entries.maxOf { preset ->
                textMeasurer.measure(
                    text = stringResource(preset.descRes),
                    style = descriptionStyle,
                    layoutDirection = layoutDirection,
                    constraints = Constraints(maxWidth = textWidthPx),
                ).lineCount
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        maxItemsInEachLine(columns)
                        columnGap(12.dp)
                        rowGap(12.dp)
                    },
                ) {
                    StackingStartPreset.entries.forEach { preset ->
                        val selected = preset == selectedPreset
                        GlassCard(
                            onClick = { onSelect(preset) },
                            modifier = Modifier.width(width),
                            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            colors = if (selected) {
                                tintedGlassCardColors(MaterialTheme.colorScheme.primaryContainer)
                            } else {
                                null
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        modifier = Modifier.size(36.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = preset.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(26.dp),
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (selected) {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = stringResource(preset.titleRes),
                                    style = titleStyle,
                                    minLines = maxTitleLines,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(preset.descRes),
                                    style = descriptionStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    minLines = maxDescriptionLines,
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryButton(
                text = stringResource(StackingR.string.stacking_start_pick_photos),
                onClick = { onStart(selectedPreset) },
            )
        }
    }
}
