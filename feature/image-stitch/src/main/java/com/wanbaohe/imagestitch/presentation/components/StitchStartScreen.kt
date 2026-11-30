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

package com.wanbaohe.imagestitch.presentation.components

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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wanbaohe.imagestitch.R as StitchR
import com.wanbaohe.imagestitch.domain.StitchMode
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


internal enum class StitchStartPreset(
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val icon: ImageVector,
    val mode: StitchMode,
    val autoDedup: Boolean,
) {
    LONG_SCREENSHOT(
        titleRes = StitchR.string.stitch_preset_dedup,
        descRes = StitchR.string.stitch_preset_dedup_desc,
        icon = CoreIcons.Outlined.LineMagic,
        mode = StitchMode.Vertical,
        autoDedup = true,
    ),
    VERTICAL(
        titleRes = StitchR.string.stitch_preset_vertical,
        descRes = StitchR.string.stitch_preset_vertical_desc,
        icon = CoreIcons.Outlined.LineTableRows,
        mode = StitchMode.Vertical,
        autoDedup = false,
    ),
    HORIZONTAL(
        titleRes = StitchR.string.stitch_preset_horizontal,
        descRes = StitchR.string.stitch_preset_horizontal_desc,
        icon = CoreIcons.Outlined.LineViewColumn,
        mode = StitchMode.Horizontal,
        autoDedup = false,
    ),
    GRID(
        titleRes = StitchR.string.stitch_preset_grid,
        descRes = StitchR.string.stitch_preset_grid_desc,
        icon = CoreIcons.Outlined.LineGridOn,
        mode = StitchMode.Grid.Vertical(2),
        autoDedup = false,
    ),
}

@Composable
internal fun StitchStartScreen(
    selectedPreset: StitchStartPreset,
    onSelect: (StitchStartPreset) -> Unit,
    onStart: (StitchStartPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Text(
            text = stringResource(StitchR.string.stitch_start_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(StitchR.string.stitch_start_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (maxWidth < 360.dp) 1 else 2
            val width = with(LocalDensity.current) {
                ((maxWidth.roundToPx() - 12.dp.roundToPx() * (columns - 1)) / columns).toDp()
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
                    StitchStartPreset.entries.forEach { preset ->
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
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(preset.descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                text = stringResource(StitchR.string.stitch_start_pick_photos),
                onClick = { onStart(selectedPreset) },
            )
        }
    }
}
