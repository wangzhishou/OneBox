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

package com.wanbaohe.bookkeeping.screen.tab

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.category.CategoryManagementDialog
import com.shifenmiao.common.components.category.ManageableItem
import com.shifenmiao.model.Source
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.data.utils.getPath
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.wanbaohe.bookkeeping.R
import com.wanbaohe.bookkeeping.component.BookkeepingComponent
import com.wanbaohe.bookkeeping.model.BookkeepingCategoryUi
import com.wanbaohe.bookkeeping.model.BookkeepingRecordType
import com.wanbaohe.bookkeeping.screen.util.bookkeepingCategoryIcon
import com.wanbaohe.core.ui.utils.content_pickers.FileType
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxGroupDivider
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.core.ui.widget.system.OneBoxListItem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// 设置 Tab 入口
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun SettingsTab(
    component: BookkeepingComponent,
    modifier: Modifier = Modifier,
) {
    val allCategories by component.allCategoriesFlow.collectAsState()
    val uiState by component.uiState.collectAsState()

    val context = LocalComponentActivity.current
    val backupFailedText = stringResource(R.string.bookkeeping_backup_failed)
    val restoreFailedText = stringResource(R.string.bookkeeping_restore_failed)
    val restoreEmptyCategoriesText = stringResource(R.string.bookkeeping_restore_empty_categories)
    val csvExportFailedText = stringResource(R.string.bookkeeping_csv_export_failed)
    val csvImportFailedText = stringResource(R.string.bookkeeping_csv_import_failed)
    val backupFileName = stringResource(
        R.string.bookkeeping_backup_file_name,
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
    )
    val csvFileName = stringResource(
        R.string.bookkeeping_csv_file_name,
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
    )

    var managingType by remember { mutableStateOf<BookkeepingRecordType?>(null) }
    var showCurrencyPicker by remember { mutableStateOf(false) }

    val backupCreator = rememberFileCreator(
        mimeType = MimeType.Json,
        onSuccess = { uri ->
            component.exportBackup(
                onSuccess = { json ->
                    if (context.writeTextToUri(uri, json)) {
                        SaveSuccessNotifier.notifyFileSaved(
                            fileUri = uri.toString(),
                            fileName = backupFileName,
                            savingPath = uri.toString().getPath(context).removeSuffix("/$backupFileName")
                        )
                    } else {
                        AppToastHost.showToast(backupFailedText)
                    }
                },
                onFailure = { AppToastHost.showToast(backupFailedText) },
            )
        }
    )
    val restorePicker = rememberFilePicker(
        type = FileType.Single,
        mimeType = MimeType.ImportText,
        onSuccess = { uris ->
            val uri = uris.firstOrNull() ?: return@rememberFilePicker
            val json = context.readTextFromUri(uri)
            if (json.isNullOrBlank()) {
                AppToastHost.showToast(restoreFailedText)
                return@rememberFilePicker
            }
            component.restoreBackup(
                json = json,
                onSuccess = { result ->
                    AppToastHost.showToast(
                        context.getString(
                            R.string.bookkeeping_restore_success,
                            result.categoryCount,
                            result.recordCount,
                        )
                    )
                },
                onFailure = { throwable ->
                    val message = if (throwable.message == "categories_empty") {
                        restoreEmptyCategoriesText
                    } else {
                        restoreFailedText
                    }
                    AppToastHost.showToast(message)
                },
            )
        }
    )
    val csvExportCreator = rememberFileCreator(
        mimeType = MimeType.Csv,
        onSuccess = { uri ->
            component.exportCsv(
                context = context,
                uri = uri,
                onSuccess = {
                    SaveSuccessNotifier.notifyFileSaved(
                        fileUri = uri.toString(),
                        fileName = csvFileName,
                        savingPath = uri.toString().getPath(context).removeSuffix("/$csvFileName")
                    )
                },
                onFailure = { AppToastHost.showToast(csvExportFailedText) },
            )
        }
    )
    val csvImportPicker = rememberFilePicker(
        type = FileType.Single,
        mimeType = MimeType.Csv,
        onSuccess = { uris ->
            val uri = uris.firstOrNull() ?: return@rememberFilePicker
            component.importCsv(
                context = context,
                uri = uri,
                onSuccess = { count ->
                    AppToastHost.showToast(
                        context.getString(R.string.bookkeeping_csv_import_success, count)
                    )
                },
                onFailure = { AppToastHost.showToast(csvImportFailedText) },
            )
        }
    )

    val listState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 120.dp)
    )

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = OneBoxDesignSystem.screenPadding,
            end = OneBoxDesignSystem.screenPadding,
            top = 10.dp,
            bottom = 80.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header_categories", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(R.string.bookkeeping_category_settings),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "cat_expense", contentType = "category_section") {
            CategorySectionCard(
                title = stringResource(R.string.bookkeeping_expense),
                chipContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                onChipContainerColor = MaterialTheme.colorScheme.onSecondaryContainer,
                categories = allCategories.expense,
                onManage = { managingType = BookkeepingRecordType.EXPENSE },
                onAdd = { component.addCategory(it, BookkeepingRecordType.EXPENSE) },
            )
        }

        item(key = "cat_income", contentType = "category_section") {
            CategorySectionCard(
                title = stringResource(R.string.bookkeeping_income),
                chipContainerColor = MaterialTheme.colorScheme.primaryContainer,
                onChipContainerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                categories = allCategories.income,
                onManage = { managingType = BookkeepingRecordType.INCOME },
                onAdd = { component.addCategory(it, BookkeepingRecordType.INCOME) },
            )
        }

        item(key = "cat_excluded", contentType = "category_section") {
            CategorySectionCard(
                title = stringResource(R.string.bookkeeping_excluded),
                chipContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                onChipContainerColor = MaterialTheme.colorScheme.onTertiaryContainer,
                categories = allCategories.excluded,
                onManage = { managingType = BookkeepingRecordType.EXCLUDED },
                onAdd = { component.addCategory(it, BookkeepingRecordType.EXCLUDED) },
            )
        }

        item(key = "header_prefs", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(R.string.bookkeeping_preference_section),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
            )
        }

        item(key = "pref_currency", contentType = "action_group") {
            OneBoxSectionCard(
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                SettingsRowItem(
                    title = stringResource(R.string.bookkeeping_currency_title),
                    description = "${uiState.currency.symbol} ${uiState.currency.code} · " +
                        stringResource(R.string.bookkeeping_currency_desc),
                    icon = Icons.Outlined.LineAccountBalance,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { showCurrencyPicker = true },
                )
            }
        }

        item(key = "header_tools", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(R.string.bookkeeping_tool_section),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
            )
        }

        item(key = "tools_group", contentType = "action_group") {
            OneBoxSectionCard(
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                SettingsRowItem(
                    title = stringResource(R.string.bookkeeping_tool_backup_title),
                    description = stringResource(R.string.bookkeeping_tool_backup_desc),
                    icon = Icons.Outlined.LineArchive,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { backupCreator.make(backupFileName) },
                )
                OneBoxGroupDivider(modifier = Modifier.padding(start = 64.dp, end = 14.dp))
                SettingsRowItem(
                    title = stringResource(R.string.bookkeeping_tool_restore_title),
                    description = stringResource(R.string.bookkeeping_tool_restore_desc),
                    icon = Icons.Outlined.LineUploadFile,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { restorePicker.pickFile() },
                )
                OneBoxGroupDivider(modifier = Modifier.padding(start = 64.dp, end = 14.dp))
                SettingsRowItem(
                    title = stringResource(R.string.bookkeeping_tool_csv_export_title),
                    description = stringResource(R.string.bookkeeping_tool_csv_export_desc),
                    icon = Icons.Outlined.LineArchive,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { csvExportCreator.make(csvFileName) },
                )
                OneBoxGroupDivider(modifier = Modifier.padding(start = 64.dp, end = 14.dp))
                SettingsRowItem(
                    title = stringResource(R.string.bookkeeping_tool_csv_import_title),
                    description = stringResource(R.string.bookkeeping_tool_csv_import_desc),
                    icon = Icons.Outlined.LineUploadFile,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { csvImportPicker.pickFile() },
                )
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selected = uiState.currency,
            onDismiss = { showCurrencyPicker = false },
            onSelect = { currency ->
                component.onCurrencyChange(currency)
                showCurrencyPicker = false
            },
        )
    }

    managingType?.let { type ->
        val rawList = when (type) {
            BookkeepingRecordType.EXPENSE -> allCategories.expense
            BookkeepingRecordType.INCOME -> allCategories.income
            BookkeepingRecordType.EXCLUDED -> allCategories.excluded
        }
        val manageableItems = rawList.map {
            BookkeepingManageableItem(it, if (it.isDefault) Source.SYSTEM else Source.LOCAL)
        }
        val dialogTitle = when (type) {
            BookkeepingRecordType.EXPENSE -> "${stringResource(R.string.bookkeeping_expense)}${stringResource(R.string.bookkeeping_category_settings)}"
            BookkeepingRecordType.INCOME -> "${stringResource(R.string.bookkeeping_income)}${stringResource(R.string.bookkeeping_category_settings)}"
            BookkeepingRecordType.EXCLUDED -> stringResource(R.string.bookkeeping_excluded)
        }
        CategoryManagementDialog(
            items = manageableItems,
            title = dialogTitle,
            onDismiss = { managingType = null },
            onAdd = { name -> component.addCategory(name, type) },
            onDelete = { item -> component.removeCategory(item.categoryId) },
            onRename = { item, newName -> component.renameCategory(item.categoryId, newName) },
            onReorder = { orderedItems ->
                component.reorderCategories(orderedItems.map { it.categoryId })
            },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 分类区块卡片（精简头部 + 语义图标胶囊 + 修复勾选按钮隐身 Bug）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CategorySectionCard(
    title: String,
    chipContainerColor: Color,
    onChipContainerColor: Color,
    categories: List<BookkeepingCategoryUi>,
    onManage: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var showAddInput by remember { mutableStateOf(false) }
    var addName by remember { mutableStateOf("") }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        borderWidth = 0.dp,
        style = GlassStyle.Regular,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${categories.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = {
                            showAddInput = !showAddInput
                            if (!showAddInput) addName = ""
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.bookkeeping_add_new_category),
                            modifier = Modifier.size(18.dp),
                            tint = onChipContainerColor,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(ThemeCorners(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(onClick = onManage)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineTune,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.bookkeeping_category_manage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (categories.isEmpty()) {
                Text(
                    text = stringResource(R.string.bookkeeping_category_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlexBox(
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    categories.forEach { cat ->
                        Row(
                            modifier = Modifier
                                .clip(OneBoxDesignSystem.chipShape)
                                .background(chipContainerColor)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = bookkeepingCategoryIcon(cat.iconKey),
                                contentDescription = null,
                                tint = onChipContainerColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = onChipContainerColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (showAddInput) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassOutlinedTextField(
                        value = addName,
                        onValueChange = { addName = it },
                        placeholder = { Text(stringResource(R.string.bookkeeping_new_category)) },
                        colors = AppTheme.colors.getOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                    )
                    // 修复原前景/背景同色导致勾选图标隐身的 Bug
                    IconButton(
                        onClick = {
                            if (addName.isNotBlank()) {
                                onAdd(addName)
                                addName = ""
                                showAddInput = false
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                            .background(chipContainerColor),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = stringResource(R.string.bookkeeping_confirm),
                            tint = onChipContainerColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    description: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
) {
    OneBoxListItem(
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            OneBoxLeadingIconBadge(
                icon = icon,
                containerColor = iconContainerColor,
                iconTint = iconTint,
            )
        },
        onClick = onClick,
        contained = false,
    )
}

@Composable
private fun CurrencyPickerDialog(
    selected: AppCurrency,
    onDismiss: () -> Unit,
    onSelect: (AppCurrency) -> Unit,
) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bookkeeping_currency_title)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(AppCurrency.entries.toList(), key = { it.code }) { currency ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                            .clickable { onSelect(currency) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = currency.symbol,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            modifier = Modifier.width(36.dp),
                        )
                        Text(
                            text = currency.code,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (currency == selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(com.shifenmiao.core.R.string.close))
            }
        },
    )
}

private fun Context.writeTextToUri(uri: Uri, content: String): Boolean {
    return runCatching {
        contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(content)
        } ?: error("output_stream_null")
    }.isSuccess
}

private fun Context.readTextFromUri(uri: Uri): String? {
    return runCatching {
        contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            reader.readText()
        }
    }.getOrNull()
}

private data class BookkeepingManageableItem(
    private val categoryUi: BookkeepingCategoryUi,
    override val source: Source,
) : ManageableItem {
    val categoryId: String get() = categoryUi.id
    override val id: Int get() = categoryUi.id.hashCode()
    override val name: String get() = categoryUi.name
    override val order: Int get() = categoryUi.sortOrder
    override val canEdit: Boolean? get() = !categoryUi.isDefault
}
