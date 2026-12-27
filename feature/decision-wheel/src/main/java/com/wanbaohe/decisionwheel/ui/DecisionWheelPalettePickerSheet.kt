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

package com.wanbaohe.decisionwheel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.theme.toColor
import com.wanbaohe.core.ui.widget.color_picker.ColorSelection
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.decisionwheel.R

/**
 * 决策转盘配色方案面板（基于 M3 HCT 感知等明度色轮实时预览）。
 */
@Composable
fun DecisionWheelPalettePickerSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    initialBaseColor: Color,
    previewCount: Int,
    onConfirm: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val safePreviewCount = remember(previewCount) { previewCount.coerceAtLeast(2) }
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f

    var tempColorInt by remember(visible, initialBaseColor) {
        mutableIntStateOf(initialBaseColor.toArgb())
    }
    val tempColor = remember(tempColorInt) { Color(tempColorInt) }

    val previewColors by remember(tempColorInt, safePreviewCount, isDark) {
        derivedStateOf {
            ColorGenerator.generateHarmoniousWheelColors(
                baseColor = tempColor,
                count = safePreviewCount,
                isDark = isDark
            )
        }
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.palette_scheme),
        confirmButton = {
            OnePrimaryButton(
                text = stringResource(R.string.apply),
                onClick = {
                    onConfirm(Color(tempColorInt))
                    onDismiss()
                },
            )
        },
        sheetContent = {
            Column(
                modifier = modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassSurface(
                    shape = OneBoxDesignSystem.sectionCardShape,
                    style = GlassStyle.Regular,
                    color = colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val rimColor = colorScheme.onSurface.copy(alpha = 0.22f)
                        val centerColor = colorScheme.surfaceContainerHigh
                        Canvas(modifier = Modifier.size(56.dp)) {
                            val d = size.minDimension
                            val pad = 2.dp.toPx()
                            val sweep = 360f / previewColors.size
                            previewColors.forEachIndexed { idx, c ->
                                drawArc(
                                    color = c,
                                    startAngle = idx * sweep - 90f,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    topLeft = Offset(pad, pad),
                                    size = Size(d - pad * 2, d - pad * 2)
                                )
                            }
                            drawCircle(
                                color = rimColor,
                                radius = (d - pad * 2) * 0.5f,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(color = centerColor, radius = d * 0.16f)
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.options_list_count, safePreviewCount),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colorScheme.onSurface
                                )
                                OneSecondaryButton(
                                    text = stringResource(R.string.palette_scheme),
                                    leadingIcon = Icons.Outlined.LineTheme,
                                    onClick = { tempColorInt = colorScheme.primary.toArgb() }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                previewColors.forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(ThemeCorners(8.dp))
                                            .background(c)
                                    )
                                }
                            }
                        }
                    }
                }

                ColorSelection(
                    value = tempColorInt.toColor(),
                    onValueChange = { tempColorInt = it.toArgb() },
                    infoContainerColor = colorScheme.surfaceContainer
                )
            }
        }
    )

    LaunchedEffect(visible) {
        if (visible) {
            tempColorInt = initialBaseColor.toArgb()
        }
    }
}
