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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.BottomSaveCancelBar
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeAddMilestoneComponent
import com.shifenmiao.lifetime.domain.model.PersonalMilestone
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.lifetime.ui.EventFormFields

@Composable
fun LifeTimeAddMilestoneScreen(
    component: LifeTimeAddMilestoneComponent
) {
    val uiState by component.uiState.collectAsState()

    if (uiState.isLoading) {
        BaseScreen(
            title = stringResource(R.string.lifetime_loading),
            onGoBack = { component.onGoBack() }
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.lifetime_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    MilestoneForm(
        initial = uiState.milestone,
        onCancel = { component.onGoBack() },
        onSave = component::save,
    )
}

@Composable
private fun MilestoneForm(
    initial: PersonalMilestone?,
    onCancel: () -> Unit,
    onSave: (PersonalMilestone) -> Unit,
) {
    val isEditing = initial != null
    // 编辑时用原记录做默认值；remember key 用 id，切换记录会重置表单
    val name = rememberTextFieldState(initial?.name.orEmpty())
    var selectedIconKey by rememberSaveable(initial?.id) { mutableStateOf(initial?.iconKey ?: "EmojiEvents") }
    var targetDate by rememberSaveable(initial?.id) { mutableStateOf(initial?.targetDate) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val note = rememberTextFieldState(initial?.note.orEmpty())
    var hasSubmitted by rememberSaveable { mutableStateOf(false) }

    val trimmedName = name.text.toString().trim()
    val isNameValid = trimmedName.isNotEmpty()
    val isTargetDateValid = targetDate != null
    val canSave = isNameValid && isTargetDateValid
    val shouldShowNameError = hasSubmitted && !isNameValid
    val shouldShowTargetDateError = hasSubmitted && !isTargetDateValid
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val dateCardContainerColor = if (shouldShowTargetDateError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val datePlaceholderColor = if (shouldShowTargetDateError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        placeholderColor
    }

    BaseScreen(
        title = stringResource(
            if (isEditing) R.string.lifetime_edit_milestone else R.string.lifetime_add_milestone
        ),
        onGoBack = onCancel,
        consumeImeInsets = true,
        bottomBar = {
            BottomSaveCancelBar(
                primaryIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                secondaryIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                onCancel = onCancel,
                onSave = {
                    hasSubmitted = true
                    if (!canSave) return@BottomSaveCancelBar

                    // 编辑时保留 id / 创建时间 / 排序等原字段，只改表单里的四项
                    val base = initial ?: PersonalMilestone(name = trimmedName)
                    onSave(
                        base.copy(
                            name = trimmedName,
                            iconKey = selectedIconKey,
                            targetDate = targetDate,
                            note = note.text.toString().takeIf { it.isNotBlank() }
                        )
                    )
                },
                saveEnabled = true,
                saveText = stringResource(
                    if (isEditing) R.string.lifetime_note_save else R.string.lifetime_add_milestone
                )
            )
        },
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
            // Name input
            EventFormFields(
                name = name,
                title = R.string.lifetime_milestone_name_hint,
                placeholder = R.string.lifetime_milestone_name_placeholder,
                error = if (shouldShowNameError) R.string.lifetime_validation_milestone_name_required else null,
                icon = selectedIconKey,
                onIcon = { selectedIconKey = it }
            )

            // Target date
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = OneBoxDesignSystem.sectionCardShape,
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = dateCardContainerColor
                ),
                onClick = { showDatePicker = true }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(OneBoxDesignSystem.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)
                ) {
                    OneBoxSectionHeader(
                        title = stringResource(R.string.lifetime_milestone_target_date)
                    )
                    if (targetDate != null) {
                        Text(
                            text = stringResource(R.string.lifetime_date_ymd, targetDate!!.year, targetDate!!.monthValue, targetDate!!.dayOfMonth),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.lifetime_select_date),
                            style = MaterialTheme.typography.titleMedium,
                            color = datePlaceholderColor
                        )
                    }
                }
            }
            if (shouldShowTargetDateError) {
                Text(
                    text = stringResource(R.string.lifetime_validation_milestone_target_date_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = OneBoxDesignSystem.compactSpacing)
                )
            }

            // Note
            Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
                OneBoxSectionHeader(
                    title = stringResource(R.string.lifetime_milestone_note)
                )
                OneBoxOutlinedTextField(
                    state = note,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.lifetime_milestone_note_placeholder),
                            color = placeholderColor
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))
        }
    }

    if (showDatePicker) {
        ChineseDatePickerDialog(
            initialDate = targetDate,
            onDateSelected = { date ->
                targetDate = date
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}
