/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.colortools.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Analogous
import com.t8rin.imagetoolbox.core.resources.icons.AnalogousComplementary
import com.t8rin.imagetoolbox.core.resources.icons.Complementary
import com.t8rin.imagetoolbox.core.resources.icons.SplitComplementary
import com.t8rin.imagetoolbox.core.resources.icons.SquareHarmony
import com.t8rin.imagetoolbox.core.resources.icons.Tetradic
import com.t8rin.imagetoolbox.core.resources.icons.Triadic
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.HarmonyType
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.color_picker.LargeColorBlock
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton

@Composable
internal fun ColorHarmonies(
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    onSaveToPalette: (List<Color>) -> Unit,
) {
    var selectedHarmony by rememberSaveable {
        mutableStateOf(HarmonyType.TRIADIC)
    }
    val harmonies by remember(selectedColor, selectedHarmony) {
        derivedStateOf {
            ColorSpaceConverter.applyHarmony(selectedColor, selectedHarmony)
        }
    }

    Column {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HarmonyType.entries.forEach {
                EnhancedChip(
                    selected = it == selectedHarmony,
                    onClick = { selectedHarmony = it },
                    selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = it.icon(),
                        contentDescription = it.title()
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = selectedHarmony,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                },
                modifier = Modifier.weight(1f),
                label = "harmony_title"
            ) {
                Text(
                    text = it.title(),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            EnhancedIconButton(
                onClick = { onSaveToPalette(harmonies) },
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(CoreR.string.image_palette_save_all)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            harmonies.forEach { color ->
                val hex = ColorSpaceConverter.formatHexWithAlpha(color)
                LargeColorBlock(
                    color = color,
                    primaryText = hex,
                    onClick = {
                        Clipboard.copy(
                            text = hex,
                            message = CoreR.string.color_copied
                        )
                    },
                    onLongClick = { onSelectColor(color) },
                    modifier = Modifier
                        .heightIn(min = 120.dp)
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HarmonyType.title(): String = when (this) {
    HarmonyType.COMPLEMENTARY -> stringResource(CoreR.string.harmony_complementary)
    HarmonyType.ANALOGOUS -> stringResource(CoreR.string.harmony_analogous)
    HarmonyType.TRIADIC -> stringResource(CoreR.string.harmony_triadic)
    HarmonyType.SPLIT_COMPLEMENTARY -> stringResource(CoreR.string.harmony_split_complementary)
    HarmonyType.TETRADIC -> stringResource(CoreR.string.harmony_tetradic)
    HarmonyType.SQUARE -> stringResource(CoreR.string.harmony_square)
    HarmonyType.ANALOGOUS_COMPLEMENTARY -> stringResource(CoreR.string.harmony_analogous_complementary)
}

private fun HarmonyType.icon(): ImageVector = when (this) {
    HarmonyType.COMPLEMENTARY -> Icons.Filled.Complementary
    HarmonyType.ANALOGOUS -> Icons.Filled.Analogous
    HarmonyType.ANALOGOUS_COMPLEMENTARY -> Icons.Filled.AnalogousComplementary
    HarmonyType.TRIADIC -> Icons.Filled.Triadic
    HarmonyType.SPLIT_COMPLEMENTARY -> Icons.Filled.SplitComplementary
    HarmonyType.TETRADIC -> Icons.Filled.Tetradic
    HarmonyType.SQUARE -> Icons.Filled.SquareHarmony
}
