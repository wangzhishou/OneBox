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

package com.t8rin.imagetoolbox.feature.pick_color.presentation.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.colordetector.ImageColorDetector
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.theme.inverse
import com.wanbaohe.core.ui.theme.outlineVariant
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.toHex
import com.wanbaohe.core.ui.widget.buttons.PanModeButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalSheetDragHandle
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.flatGlassContainer
import com.wanbaohe.core.ui.widget.modifier.shimmer
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy

@Composable
fun PickColorFromImageSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    bitmap: Bitmap?,
    onColorChange: (Color) -> Unit,
    color: Color,
    onApplyColor: ((Color) -> Unit)? = null,
) {
    val settingsState = LocalSettingsState.current

    var panEnabled by rememberSaveable { mutableStateOf(false) }

    EnhancedModalBottomSheet(
        sheetContent = {
            Column(
                modifier = Modifier.navigationBarsPadding()
            ) {
                remember(bitmap) { bitmap?.asImageBitmap() }?.let {
                    ImageColorDetector(
                        panEnabled = panEnabled,
                        color = color,
                        imageBitmap = it,
                        onColorChange = onColorChange,
                        isMagnifierEnabled = settingsState.magnifierEnabled,
                        boxModifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .flatGlassContainer(
                                shape = ShapeDefaults.extraSmall,
                                color = MaterialTheme.colorScheme
                                    .outlineVariant()
                                    .copy(alpha = 0.1f),
                                resultPadding = 0.dp
                            )
                            .transparencyChecker()
                    )
                } ?: Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .flatGlassContainer(
                            shape = ShapeDefaults.extraSmall,
                            color = MaterialTheme.colorScheme
                                .outlineVariant()
                                .copy(alpha = 0.1f),
                            resultPadding = 0.dp
                        )
                        .shimmer(true)
                )

                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(end = 16.dp)
                                .flatGlassContainer(
                                    color = MaterialTheme.colorScheme.surfaceContainer
                                )
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 16.dp)
                                    .glassBackground(
                                        style = GlassStyle.Thin,
                                        color = animateColorAsState(color).value,
                                        shape = ShapeDefaults.small,
                                        borderWidth = 0.dp,
                                    )
                                    .size(40.dp)
                                    .hapticsClickable {
                                        Clipboard.copy(
                                            text = color.toHex(),
                                            message = R.string.color_copied
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                                    contentDescription = stringResource(R.string.copy),
                                    tint = animateColorAsState(
                                        color.inverse(
                                            fraction = { cond ->
                                                if (cond) 0.8f
                                                else 0.5f
                                            },
                                            darkMode = color.luminance() < 0.3f
                                        )
                                    ).value,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                modifier = Modifier
                                    .hapticsClickable {
                                        Clipboard.copy(
                                            text = color.toHex(),
                                            message = R.string.color_copied
                                        )
                                    }
                                    .glassBackground(
                                        style = GlassStyle.Thin,
                                        shape = ShapeDefaults.mini,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        borderWidth = 0.dp,
                                    )
                                    .padding(horizontal = 8.dp),
                                text = color.toHex(),
                                style = LocalTextStyle.current.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    PanModeButton(
                        selected = panEnabled,
                        onClick = { panEnabled = !panEnabled }
                    )
                    if (onApplyColor != null) {
                        Spacer(Modifier.width(8.dp))
                        EnhancedButton(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = {
                                onApplyColor(color)
                                onDismiss()
                            },
                        ) {
                            Text(text = stringResource(R.string.ok))
                        }
                    }
                }
            }
        },
        dragHandle = {
            EnhancedModalSheetDragHandle(
                color = Color.Transparent,
                drawStroke = false,
                heightWhenDisabled = 20.dp
            )
        },
        visible = visible,
        onDismiss = {
            if (!it) onDismiss()
        }
    )
}
