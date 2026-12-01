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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.color_picker.LargeColorBlock
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton

/** 色彩学中性灰（约 56% 明度），用于向基色混入生成 Tone（色调）阶梯 */
private val NeutralToneGray = Color(0xFF8E918F)

@Composable
internal fun ColorShading(
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    onSaveToPalette: (List<Color>) -> Unit
) {
    var shadingVariation by rememberSaveable {
        mutableIntStateOf(5)
    }
    val shadingColumns by remember(selectedColor, shadingVariation) {
        derivedStateOf {
            listOf(
                CoreR.string.tints to ColorSpaceConverter.mixColors(
                    base = selectedColor,
                    target = Color.White,
                    variations = shadingVariation,
                    maxPercent = 0.8f
                ),
                CoreR.string.tones to ColorSpaceConverter.mixColors(
                    base = selectedColor,
                    target = NeutralToneGray,
                    variations = shadingVariation,
                    maxPercent = 0.9f
                ),
                CoreR.string.shades to ColorSpaceConverter.mixColors(
                    base = selectedColor,
                    target = Color.Black,
                    variations = shadingVariation,
                    maxPercent = 0.9f
                )
            )
        }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VariationSlider(
                value = shadingVariation,
                onValueChange = { shadingVariation = it },
                modifier = Modifier.weight(1f)
            )
            EnhancedIconButton(
                onClick = {
                    onSaveToPalette(shadingColumns.flatMap { it.second })
                },
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(CoreR.string.image_palette_save_all)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            shadingColumns.forEach { (titleRes, colors) ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.labelLarge
                    )
                    colors.forEach { color ->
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
                                .heightIn(min = 100.dp)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
