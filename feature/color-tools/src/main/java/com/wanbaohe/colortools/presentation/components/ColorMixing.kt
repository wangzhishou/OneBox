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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.dynamic.theme.ColorTuple
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface

@Composable
internal fun ColorMixing(
    selectedColor: Color,
    appColorTuple: ColorTuple,
    onSelectColor: (Color) -> Unit,
    onSaveToPalette: (List<Color>) -> Unit,
) {
    var mixingVariation by rememberSaveable { mutableIntStateOf(8) }
    var colorToMix by rememberSaveable(stateSaver = com.wanbaohe.core.ui.widget.saver.ColorSaver) {
        mutableStateOf(appColorTuple.tertiary ?: Color.Yellow)
    }
    val mixedColors = remember(selectedColor, mixingVariation, colorToMix) {
        ColorSpaceConverter.mixColors(
            base = selectedColor,
            target = colorToMix,
            variations = mixingVariation,
            maxPercent = 1f
        )
    }
    val mixLabels = remember(mixedColors.size) {
        List(mixedColors.size) { index ->
            if (mixedColors.size <= 1) "0%" else "${(index * 100f / (mixedColors.size - 1)).toInt()}%"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ColorRowSelector(
            value = colorToMix,
            onValueChange = { colorToMix = it },
            modifier = Modifier.fillMaxWidth(),
            icon = null,
            title = stringResource(CoreR.string.color_to_mix)
        )

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
            shape = MaterialTheme.shapes.large
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VariationSlider(
                    value = mixingVariation,
                    onValueChange = { mixingVariation = it },
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    onClick = { onSaveToPalette(mixedColors) },
                    modifier = Modifier.size(40.dp),
                    style = GlassStyle.Medium,
                    glassBorderWidth = 0.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(CoreR.string.image_palette_save_all),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        ColorSwatchGrid(
            colors = mixedColors,
            roleLabels = mixLabels,
            onColorClick = { color, _ -> onSelectColor(color) },
            onCopyColor = { color ->
                Clipboard.copy(
                    text = ColorSpaceConverter.formatHexWithAlpha(color),
                    message = CoreR.string.color_copied
                )
            }
        )
    }
}
