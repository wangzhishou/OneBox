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

package com.wanbaohe.bookkeeping.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBackspace
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.base.ui.picker.ChineseDatePickerDialog
import com.wanbaohe.bookkeeping.R
import com.wanbaohe.bookkeeping.component.BookkeepingComponent
import com.wanbaohe.bookkeeping.model.BookkeepingRecordType
import com.wanbaohe.bookkeeping.model.CategoriesGrouped
import com.wanbaohe.bookkeeping.screen.sheet.CategoryPickerSheet
import com.wanbaohe.bookkeeping.screen.util.bookkeepingCategoryIcon
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.LocalDate

@Composable
fun AddRecordScreen(component: BookkeepingComponent) {
    val uiState by component.uiState.collectAsState()
    val allCategories by component.allCategoriesFlow.collectAsState()

    var showDatePicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var keypadExpanded by remember { mutableStateOf(true) }

    val isEditing = uiState.editingRecordId != null

    val selectedCategory = remember(uiState.categories, uiState.selectedCategoryId) {
        uiState.categories.firstOrNull { it.id == uiState.selectedCategoryId }
    }
    val selectedCategoryName = selectedCategory?.name
        ?: getString(R.string.bookkeeping_selected_category_empty)
    val selectedCategoryIcon = bookkeepingCategoryIcon(selectedCategory?.iconKey.orEmpty())

    val pickerCategories = remember(uiState.selectedType, allCategories) {
        when (uiState.selectedType) {
            BookkeepingRecordType.EXPENSE -> CategoriesGrouped(expense = allCategories.expense)
            BookkeepingRecordType.INCOME -> CategoriesGrouped(income = allCategories.income)
            BookkeepingRecordType.EXCLUDED -> CategoriesGrouped(excluded = allCategories.excluded)
        }
    }

    val successMessage = getString(
        if (isEditing) R.string.bookkeeping_edit_success
        else R.string.bookkeeping_submit_success
    )
    val invalidMessage = getString(R.string.bookkeeping_submit_invalid_amount)

    val submit: () -> Unit = {
        when {
            uiState.selectedCategoryId == null -> {
                AppToastHost.showToast(getString(R.string.bookkeeping_category_required))
            }
            if (isEditing) component.submitEditRecord() else component.submitRecord() -> {
                AppToastHost.showToast(successMessage)
            }
            else -> {
                AppToastHost.showToast(invalidMessage)
            }
        }
    }

    val dateLabel = if (uiState.selectedDate == LocalDate.now()) {
        stringResource(R.string.bookkeeping_today_label)
    } else {
        "${uiState.selectedDate.monthValue}/${uiState.selectedDate.dayOfMonth}"
    }

    BaseScreen(
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.bookkeeping_edit_record_title
                    else R.string.bookkeeping_add_record_title
                ),
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
            ) {
                val contentBottomPadding = if (keypadExpanded) 332.dp else 88.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = AppTheme.dimens.pageHorizontal)
                        .padding(top = 12.dp, bottom = contentBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 类型切换胶囊
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassBackground(
                                style = GlassStyle.Thin,
                                shape = ThemeCorners(99.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                borderWidth = 0.dp,
                            )
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TypeButton(
                            text = stringResource(R.string.bookkeeping_expense),
                            selected = uiState.selectedType == BookkeepingRecordType.EXPENSE,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            onSelectedContainerColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { component.onTypeChange(BookkeepingRecordType.EXPENSE) },
                            modifier = Modifier.weight(1f),
                        )
                        TypeButton(
                            text = stringResource(R.string.bookkeeping_income),
                            selected = uiState.selectedType == BookkeepingRecordType.INCOME,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            onSelectedContainerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = { component.onTypeChange(BookkeepingRecordType.INCOME) },
                            modifier = Modifier.weight(1f),
                        )
                        TypeButton(
                            text = stringResource(R.string.bookkeeping_excluded),
                            selected = uiState.selectedType == BookkeepingRecordType.EXCLUDED,
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            onSelectedContainerColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = { component.onTypeChange(BookkeepingRecordType.EXCLUDED) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // 无边框居中大字金额舞台
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = uiState.currency.symbol,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Text(
                                text = uiState.amountInput.ifEmpty {
                                    if (uiState.currency.fractionDigits == 0) "0" else "0.00"
                                },
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 52.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (uiState.amountInput.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CompactSelectorPill(
                                icon = selectedCategoryIcon,
                                label = selectedCategoryName,
                                highlighted = uiState.selectedCategoryId != null,
                                onClick = { showCategoryPicker = true },
                            )
                            CompactSelectorPill(
                                icon = Icons.Outlined.LineCalendar,
                                label = dateLabel,
                                highlighted = false,
                                onClick = { showDatePicker = true },
                            )
                        }
                    }

                    // 备注输入卡片
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        borderWidth = 0.dp,
                        style = GlassStyle.Regular,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            val noteState = rememberTextFieldState(initialText = uiState.noteInput)
                            val latestNote by rememberUpdatedState(uiState.noteInput)
                            LaunchedEffect(noteState) {
                                snapshotFlow { noteState.text.toString() }.collect { current ->
                                    if (current != latestNote) component.onNoteInputChange(current)
                                }
                            }
                            LaunchedEffect(uiState.noteInput) {
                                if (uiState.noteInput != noteState.text.toString()) {
                                    noteState.setTextAndPlaceCursorAtEnd(uiState.noteInput)
                                }
                            }
                            BasicTextField(
                                state = noteState,
                                lineLimits = TextFieldLineLimits.MultiLine(
                                    minHeightInLines = 2,
                                    maxHeightInLines = 4,
                                ),
                                textStyle = TextStyle(
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Normal,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                                decorator = { innerTextField ->
                                    if (noteState.text.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.bookkeeping_note_hint),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                        )
                                    }
                                    innerTextField()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // ── 底部玻璃数字键盘面板 ─────────────────────────────────────
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    shape = ThemeCorners(topStart = 24.dp, topEnd = 24.dp),
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        KeypadCollapseBar(
                            expanded = keypadExpanded,
                            noteSummary = uiState.noteInput,
                            onToggle = { keypadExpanded = !keypadExpanded },
                        )

                        AnimatedVisibility(
                            visible = keypadExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(3f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        listOf("1", "2", "3"),
                                        listOf("4", "5", "6"),
                                        listOf("7", "8", "9"),
                                        listOf(".", "0", "BACKSPACE"),
                                    ).forEach { rowKeys ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            rowKeys.forEach { key ->
                                                if (key == "BACKSPACE") {
                                                    KeypadButton(
                                                        modifier = Modifier.weight(1f),
                                                        onClick = component::deleteAmountLast,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.LineBackspace,
                                                            contentDescription = stringResource(R.string.bookkeeping_swipe_delete),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                } else {
                                                    KeypadButton(
                                                        modifier = Modifier.weight(1f),
                                                        onClick = { component.appendAmountDigit(key.first()) },
                                                    ) {
                                                        Text(
                                                            text = key,
                                                            style = MaterialTheme.typography.titleLarge.copy(
                                                                fontWeight = FontWeight.SemiBold,
                                                                fontFeatureSettings = "tnum",
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // 右侧唯一主确认操作（修复原 onPrimary/primaryContainer 低对比 Bug）
                                val confirmContainer = MaterialTheme.colorScheme.primaryContainer
                                val confirmContent = MaterialTheme.colorScheme.onPrimaryContainer
                                GlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(248.dp),
                                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                    style = GlassStyle.Medium,
                                    borderWidth = 0.dp,
                                    colors = CardDefaults.cardColors(containerColor = confirmContainer),
                                    onClick = submit,
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.bookkeeping_confirm),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = confirmContent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    )

    if (showDatePicker) {
        ChineseDatePickerDialog(
            initialDate = uiState.selectedDate,
            maxDate = LocalDate.now(),
            onDateSelected = { date ->
                component.onDateChange(date)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showCategoryPicker) {
        CategoryPickerSheet(
            title = stringResource(R.string.bookkeeping_picker_category_title),
            grouped = pickerCategories,
            showAllOption = false,
            onSelectAll = {},
            onSelectCategory = { id, _ ->
                component.onCategorySelected(id)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false },
        )
    }
}

@Composable
private fun KeypadCollapseBar(
    expanded: Boolean,
    noteSummary: String,
    onToggle: () -> Unit,
) {
    val toggleLabel = stringResource(
        if (expanded) R.string.bookkeeping_collapse_keypad
        else R.string.bookkeeping_expand_keypad
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 20.dp)
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = noteSummary.ifBlank { stringResource(R.string.bookkeeping_note_hint) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                alpha = if (noteSummary.isBlank()) 0.5f else 0.9f
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = toggleLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.LineExpandMore
                else Icons.Outlined.LineExpandLess,
                contentDescription = toggleLabel,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }
    }
}

@Composable
private fun CompactSelectorPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val shape = ThemeCorners(99.dp)
    val bg = if (highlighted) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .clip(shape)
            .glassBackground(
                style = GlassStyle.Thin,
                shape = shape,
                color = bg,
                borderWidth = 0.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TypeButton(
    text: String,
    selected: Boolean,
    selectedContainerColor: Color,
    onSelectedContainerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(ThemeCorners(99.dp))
            .background(if (selected) selectedContainerColor else Color.Transparent)
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) onSelectedContainerColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun KeypadButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    GlassCard(
        modifier = modifier.height(56.dp),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
