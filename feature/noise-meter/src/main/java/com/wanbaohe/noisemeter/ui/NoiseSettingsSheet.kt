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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVibration
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.domain.NoiseMeterSettings
import com.wanbaohe.noisemeter.domain.NoiseResponseMode
import com.wanbaohe.noisemeter.domain.NoiseWeightingMode
import java.util.Locale
import com.shifenmiao.core.R as CoreR

/**
 * 噪音检测校准与设置底部弹窗。
 */
@Composable
internal fun NoiseSettingsSheet(
    visible: Boolean,
    settings: NoiseMeterSettings,
    onDismiss: () -> Unit,
    onCalibrationChange: (Float) -> Unit,
    onResetCalibration: () -> Unit,
    onWeightingChange: (NoiseWeightingMode) -> Unit,
    onResponseChange: (NoiseResponseMode) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        dragHandle = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .align(Alignment.CenterHorizontally)
                        .size(width = 32.dp, height = 4.dp)
                        .clip(ThemeCorners(2.dp))
                        .background(colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                )
                Text(
                    text = stringResource(CoreR.string.noise_meter_settings_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. 麦克风校准偏移
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(18.dp),
                    style = GlassStyle.Regular,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(CoreR.string.noise_meter_calibration_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(CoreR.string.noise_meter_calibration_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = String.format(Locale.US, "%+.1f dB", settings.calibrationOffsetDb),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = colorScheme.onPrimaryContainer,
                                )
                                if (settings.calibrationOffsetDb != 0f) {
                                    TextButton(onClick = onResetCalibration) {
                                        Text(text = stringResource(CoreR.string.noise_meter_calibration_reset))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        GlassCustomSlider(
                            value = settings.calibrationOffsetDb,
                            onValueChange = onCalibrationChange,
                            valueRange = NoiseMeterSettings.MIN_CALIBRATION_DB..NoiseMeterSettings.MAX_CALIBRATION_DB,
                            steps = 59, // 0.5 dB 步进
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 2. 计权方式 & 响应速度
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(18.dp),
                    style = GlassStyle.Regular,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(CoreR.string.noise_meter_weighting_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlassFilterChip(
                                    selected = settings.weightingMode == NoiseWeightingMode.A_WEIGHTED,
                                    onClick = { onWeightingChange(NoiseWeightingMode.A_WEIGHTED) },
                                    label = {
                                        Text(text = stringResource(CoreR.string.noise_meter_weighting_a))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                GlassFilterChip(
                                    selected = settings.weightingMode == NoiseWeightingMode.UNWEIGHTED,
                                    onClick = { onWeightingChange(NoiseWeightingMode.UNWEIGHTED) },
                                    label = {
                                        Text(text = stringResource(CoreR.string.noise_meter_weighting_z))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(CoreR.string.noise_meter_response_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlassFilterChip(
                                    selected = settings.responseMode == NoiseResponseMode.FAST,
                                    onClick = { onResponseChange(NoiseResponseMode.FAST) },
                                    label = {
                                        Text(text = stringResource(CoreR.string.noise_meter_response_fast))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                GlassFilterChip(
                                    selected = settings.responseMode == NoiseResponseMode.SLOW,
                                    onClick = { onResponseChange(NoiseResponseMode.SLOW) },
                                    label = {
                                        Text(text = stringResource(CoreR.string.noise_meter_response_slow))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 3. 超标警戒阈值 + 震动 + 屏幕常亮
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(18.dp),
                    style = GlassStyle.Regular,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(CoreR.string.noise_meter_threshold_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(CoreR.string.noise_meter_threshold_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${settings.alertThresholdDb.toInt()} dB",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colorScheme.error,
                            )
                        }

                        GlassCustomSlider(
                            value = settings.alertThresholdDb,
                            onValueChange = onThresholdChange,
                            valueRange = NoiseMeterSettings.MIN_THRESHOLD_DB..NoiseMeterSettings.MAX_THRESHOLD_DB,
                            steps = 9, // 每 5 dB 一档
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineVibration,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(CoreR.string.noise_meter_vibrate_alert),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            GlassSwitch(
                                checked = settings.vibrateOnExceed,
                                onCheckedChange = onVibrateChange,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineLightMode,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(CoreR.string.noise_meter_keep_screen_on),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            GlassSwitch(
                                checked = settings.keepScreenOn,
                                onCheckedChange = onKeepScreenOnChange,
                            )
                        }
                    }
                }

                // 4. 隐私说明（克制单行）
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(14.dp),
                    style = GlassStyle.Thin,
                    color = colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineShield,
                            contentDescription = null,
                            tint = colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(CoreR.string.noise_meter_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}
