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

package com.wanbaohe.lifetime.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeSettingsComponent
import com.shifenmiao.lifetime.domain.LifeTimeCalculator
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.lifetime.rendering.LifetimeHourglass
import java.time.LocalDate

@Composable
fun LifeTimeSettingsScreen(
    component: LifeTimeSettingsComponent
) {
    val uiState by component.uiState.collectAsState()

    BaseScreen(
        title = stringResource(R.string.lifetime_settings),
        onGoBack = { component.onGoBack() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = OneBoxDesignSystem.screenPadding,
                    vertical = OneBoxDesignSystem.compactSpacing
                ),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.sectionSpacing)
        ) {
            val progress = remember(uiState.startDate, uiState.targetAge) {
                val start = uiState.startDate ?: LifeTimeCalculator.demoBirthDate()
                LifeTimeCalculator.calculateRemainingLife(start, uiState.targetAge).progress
            }
            LifetimeHourglass(progress, Modifier.fillMaxWidth().height(160.dp), animate = uiState.motionEnabled)
            BirthDateSection(
                startDate = uiState.startDate,
                onShowDatePicker = { component.showDatePicker() }
            )

            TargetAgeSection(
                targetAge = uiState.targetAge,
                onTargetAgeChange = { component.saveTargetAge(it) }
            )

            Column {
                HourglassOption(stringResource(CoreR.string.lifetime_sand_motion), uiState.motionEnabled, component::setMotionEnabled)
                HourglassOption(stringResource(CoreR.string.lifetime_sand_sound), uiState.soundEnabled, component::setSoundEnabled)
            }

            OnePrimaryButton(
                text = stringResource(R.string.lifetime_update_settings),
                onClick = { component.saveAndGoBack() },
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(bottom = 12.dp)
            )
        }
    }

    if (uiState.showDatePicker) {
        ChineseDatePickerDialog(
            initialDate = uiState.startDate,
            maxDate = LocalDate.now(),
            onDateSelected = { date -> component.saveStartDate(date) },
            onDismiss = { component.hideDatePicker() }
        )
    }
}

@Composable
private fun BirthDateSection(
    startDate: LocalDate?,
    onShowDatePicker: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
        OneBoxSectionHeader(
            title = stringResource(R.string.lifetime_birth_date)
        )

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = OneBoxDesignSystem.sectionCardShape,
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            onClick = onShowDatePicker
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = OneBoxDesignSystem.blockSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (startDate != null) {
                    Text(
                        text = stringResource(R.string.lifetime_date_ymd, startDate.year, startDate.monthValue, startDate.dayOfMonth),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))
                    Text(
                        text = stringResource(R.string.lifetime_tap_to_change),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = stringResource(R.string.lifetime_select_birthday),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun TargetAgeSection(
    targetAge: Int,
    onTargetAgeChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OneBoxSectionHeader(
                title = stringResource(R.string.lifetime_target_age),
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = targetAge.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = " ${stringResource(R.string.lifetime_unit_years)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        OneBoxSectionCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(OneBoxDesignSystem.blockSpacing)
            ) {
                GlassCustomSlider(
                    value = targetAge.toFloat(),
                    onValueChange = { onTargetAgeChange(it.toInt()) },
                    valueRange = 50f..120f,
                    steps = 13,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "50",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = "120",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.lifetime_target_age_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = OneBoxDesignSystem.microSpacing)
        )
    }
}

@Composable
private fun HourglassOption(label: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface)
        GlassSwitch(enabled, onCheckedChange = null)
    }
}
