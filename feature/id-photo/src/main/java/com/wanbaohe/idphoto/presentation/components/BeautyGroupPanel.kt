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

package com.wanbaohe.idphoto.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.BeautyControl
import com.wanbaohe.idphoto.domain.BeautyParamGroup
import com.wanbaohe.idphoto.domain.BeautyParamSpec
import com.wanbaohe.idphoto.domain.IdPhotoBeautyParams

/**
 * 美化参数分组面板：
 * 支持离散强度（关闭/轻度/适中/明显）、双向调节（冷/暖）、开关以及单选枚举（换正装/棚拍打光/眼镜处理）。
 */
@Composable
fun BeautyGroupPanel(
    group: BeautyParamGroup,
    draft: IdPhotoBeautyParams,
    isProcessing: Boolean,
    onLevelChange: (BeautyParamSpec, Int) -> Unit,
    onSwitchChange: (BeautyParamSpec, Boolean) -> Unit,
    onChoiceChange: (BeautyParamSpec, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = group.specs,
            key = { it.key },
            contentType = { it.control::class.simpleName ?: "beauty_item" },
        ) { spec ->
            BeautyParamCard(
                spec = spec,
                draft = draft,
                enabled = !isProcessing,
                onLevelChange = { onLevelChange(spec, it) },
                onSwitchChange = { onSwitchChange(spec, it) },
                onChoiceChange = { onChoiceChange(spec, it) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BeautyParamCard(
    spec: BeautyParamSpec,
    draft: IdPhotoBeautyParams,
    enabled: Boolean,
    onLevelChange: (Int) -> Unit,
    onSwitchChange: (Boolean) -> Unit,
    onChoiceChange: (String?) -> Unit,
) {
    val cardWidthModifier = when (spec.control) {
        is BeautyControl.SingleChoice -> Modifier.widthIn(min = 216.dp, max = 300.dp)
        else -> Modifier.widthIn(min = 180.dp, max = 236.dp)
    }

    GlassSurface(
        modifier = cardWidthModifier,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(spec.labelRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(spec.descRes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (val control = spec.control) {
                BeautyControl.Switch -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        GlassSwitch(
                            checked = draft.isEnabled(spec.key),
                            onCheckedChange = onSwitchChange,
                            enabled = enabled,
                        )
                    }
                }

                BeautyControl.Intensity -> {
                    val level = draft.level(spec.key).coerceIn(
                        IdPhotoBeautyParams.LEVEL_OFF,
                        IdPhotoBeautyParams.LEVEL_STRONG,
                    )
                    val label = stringResource(
                        when (level) {
                            IdPhotoBeautyParams.LEVEL_SUBTLE -> R.string.id_photo_bp_level_subtle
                            IdPhotoBeautyParams.LEVEL_MODERATE -> R.string.id_photo_bp_level_moderate
                            IdPhotoBeautyParams.LEVEL_STRONG -> R.string.id_photo_bp_level_strong
                            else -> R.string.id_photo_bp_level_off
                        }
                    )
                    DiscreteStepperRow(
                        value = level,
                        min = IdPhotoBeautyParams.LEVEL_OFF,
                        max = IdPhotoBeautyParams.LEVEL_STRONG,
                        label = label,
                        isActive = level != IdPhotoBeautyParams.LEVEL_OFF,
                        enabled = enabled,
                        onValueChange = onLevelChange,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                is BeautyControl.Bipolar -> {
                    val level = draft.level(spec.key).coerceIn(
                        IdPhotoBeautyParams.TONE_COOL,
                        IdPhotoBeautyParams.TONE_WARM,
                    )
                    val label = stringResource(
                        when {
                            level < 0 -> control.negativeLabelRes
                            level > 0 -> control.positiveLabelRes
                            else -> control.neutralLabelRes
                        }
                    )
                    DiscreteStepperRow(
                        value = level,
                        min = IdPhotoBeautyParams.TONE_COOL,
                        max = IdPhotoBeautyParams.TONE_WARM,
                        label = label,
                        isActive = level != IdPhotoBeautyParams.TONE_NEUTRAL,
                        enabled = enabled,
                        onValueChange = onLevelChange,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                is BeautyControl.SingleChoice -> {
                    val selectedId = draft.choice(spec.key)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        control.options.forEach { option ->
                            GlassFilterChip(
                                selected = selectedId == option.id,
                                onClick = { onChoiceChange(option.id) },
                                enabled = enabled,
                                label = {
                                    Text(
                                        text = stringResource(option.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscreteStepperRow(
    value: Int,
    min: Int,
    max: Int,
    label: String,
    isActive: Boolean,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        GlassTonalIconButton(
            onClick = { onValueChange((value - 1).coerceIn(min, max)) },
            enabled = enabled && value > min,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineMinus,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = if (isActive) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        GlassTonalIconButton(
            onClick = { onValueChange((value + 1).coerceIn(min, max)) },
            enabled = enabled && value < max,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
