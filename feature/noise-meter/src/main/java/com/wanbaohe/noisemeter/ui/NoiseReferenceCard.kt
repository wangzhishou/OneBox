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

package com.wanbaohe.noisemeter.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.domain.NoiseLevelBand
import com.shifenmiao.core.R as CoreR

/**
 * 动态联动分贝等级参考区。
 * 无外层卡片包裹（避免毛玻璃壁纸模式下出现卡套卡），每档独立平铺；
 * 当前实时声压级落在哪一档，该行自动切换为对应容器高亮色与更厚重的 GlassStyle 档位。
 */
@Composable
internal fun NoiseReferenceCard(
    activeBand: NoiseLevelBand?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(CoreR.string.noise_meter_reference_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NoiseLevelBand.entries.forEach { band ->
                val isActive = band == activeBand
                val visual = band.visualColors(colorScheme)
                val rowBg by animateColorAsState(
                    targetValue = if (isActive) visual.containerColor else colorScheme.surfaceContainer,
                    animationSpec = tween(220),
                    label = "ref_row_bg_${band.name}",
                )
                val titleColor by animateColorAsState(
                    targetValue = if (isActive) visual.contentColor else colorScheme.onSurface,
                    animationSpec = tween(220),
                    label = "ref_row_fg_${band.name}",
                )

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(16.dp),
                    style = if (isActive) GlassStyle.Medium else GlassStyle.Regular,
                    color = rowBg,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassSurface(
                            shape = ThemeCorners(10.dp),
                            style = GlassStyle.Thin,
                            color = if (isActive) visual.accentColor else colorScheme.surfaceContainerHigh,
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = band.icon(),
                                    contentDescription = null,
                                    tint = if (isActive) colorScheme.surface else visual.accentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(band.titleRes()),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                color = titleColor,
                            )
                            Text(
                                text = stringResource(band.descRes()),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isActive) {
                                    visual.contentColor.copy(alpha = 0.85f)
                                } else {
                                    colorScheme.onSurfaceVariant
                                },
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = "${band.referenceDb} dB",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (isActive) visual.contentColor else visual.accentColor,
                        )
                    }
                }
            }
        }
    }
}
