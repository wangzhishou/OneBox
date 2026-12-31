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

package com.wanbaohe.setting.memory.screen

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.database.ai.MemoryLimits
import com.shifenmiao.database.ai.entity.MemoryEntryEntity
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.setting.memory.component.MemoryManagementComponent
import com.wanbaohe.settings.R as SettingsR
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MemoryManagementScreen(
    component: MemoryManagementComponent,
) {
    BaseScreen(
        title = stringResource(R.string.profile_item_ai_memory),
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
    ) {
        MemoryManagementContent(
            component = component,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MemoryManagementContent(
    component: MemoryManagementComponent,
    modifier: Modifier = Modifier,
) {
    val globalEnabled by component.globalMemoryEnabled.collectAsState()
    val profileEntries by component.profileEntries.collectAsState()
    val logEntries by component.logEntries.collectAsState()

    // 编辑弹窗状态：null = 关闭；entry.id = 0 表示新增
    var editingEntry by remember { mutableStateOf<MemoryEntryEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<MemoryEntryEntity?>(null) }
    var showClearLogConfirm by remember { mutableStateOf(false) }

    val locale = LocalLocale.current.platformLocale
    val zoneId = remember { ZoneId.systemDefault() }
    val timeFormatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMdHm"), locale)
    }
    val dateFormatter = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMd"), locale)
    }
    // log 按日期分组（最新在前），与注入语义（日期桶）一致
    val logBuckets = remember(logEntries, dateFormatter, zoneId) {
        logEntries.groupBy {
            Instant.ofEpochMilli(it.createdAt).atZone(zoneId).format(dateFormatter)
        }
    }
    val logClearedText = stringResource(SettingsR.string.memory_log_cleared)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppTheme.dimens.pageHorizontal),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    ) {
        Spacer(modifier = Modifier.height(OneBoxDesignSystem.microSpacing))

        // 全局总开关
        OneBoxSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(SettingsR.string.memory_global_switch_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(SettingsR.string.memory_global_switch_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GlassSwitch(
                    checked = globalEnabled,
                    onCheckedChange = { component.setGlobalMemoryEnabled(it) }
                )
            }
        }

        // ─── profile 档案区（agent 只读、用户维护） ───
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OneBoxSectionHeader(
                    title = stringResource(SettingsR.string.memory_profile_section),
                    supporting = stringResource(SettingsR.string.memory_profile_supporting),
                )
            }
            GlassIconButton(
                onClick = {
                    editingEntry = MemoryEntryEntity(kind = MemoryEntryEntity.KIND_PROFILE, content = "")
                },
                showBackground = false,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                    contentDescription = stringResource(SettingsR.string.memory_add_entry),
                )
            }
        }
        if (profileEntries.isEmpty()) {
            Text(
                text = stringResource(SettingsR.string.memory_profile_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        profileEntries.forEach { entry ->
            MemoryEntryCard(
                entry = entry,
                metaText = Instant.ofEpochMilli(entry.updatedAt).atZone(zoneId).format(timeFormatter),
                onEdit = { editingEntry = entry },
                onDelete = { deletingEntry = entry },
                onToggleEnabled = { enabled -> component.setEntryEnabled(entry, enabled) },
            )
        }

        // ─── log 日志区（按日期分组，最新在前） ───
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OneBoxSectionHeader(
                    title = stringResource(SettingsR.string.memory_log_section),
                    supporting = stringResource(SettingsR.string.memory_log_supporting),
                )
            }
            GlassIconButton(
                onClick = {
                    editingEntry = MemoryEntryEntity(kind = MemoryEntryEntity.KIND_LOG, content = "")
                },
                showBackground = false,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                    contentDescription = stringResource(SettingsR.string.memory_add_entry),
                )
            }
            GlassIconButton(
                onClick = { showClearLogConfirm = true },
                enabled = logEntries.isNotEmpty(),
                showBackground = false,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = stringResource(SettingsR.string.memory_clear_log),
                )
            }
        }
        if (logEntries.isEmpty()) {
            Text(
                text = stringResource(SettingsR.string.memory_log_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        logBuckets.forEach { (date, entries) ->
            Text(
                text = date,
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            entries.forEach { entry ->
                MemoryEntryCard(
                    entry = entry,
                    metaText = buildString {
                        append(Instant.ofEpochMilli(entry.createdAt).atZone(zoneId).format(timeFormatter))
                        entry.sourceConversationId?.takeIf { it.isNotBlank() }?.let {
                            append(" · ")
                            append(stringResource(SettingsR.string.memory_source_conversation, it))
                        }
                    },
                    onEdit = { editingEntry = entry },
                    onDelete = { deletingEntry = entry },
                    onToggleEnabled = { enabled -> component.setEntryEnabled(entry, enabled) },
                )
            }
        }

        Spacer(modifier = Modifier.height(OneBoxDesignSystem.sectionSpacing))
    }

    // 新增/编辑弹窗
    editingEntry?.let { entry ->
        val contentState = remember(entry) { TextFieldState(entry.content) }
        val tooLongText = stringResource(SettingsR.string.memory_entry_too_long, MemoryLimits.MAX_ENTRY_CHARS)
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { editingEntry = null },
            title = {
                Text(
                    text = stringResource(
                        if (entry.id == 0L) SettingsR.string.memory_add_entry_title
                        else SettingsR.string.memory_edit_entry_title
                    )
                )
            },
            text = {
                GlassOutlinedTextField(
                    state = contentState,
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
                    placeholder = {
                        Text(text = stringResource(SettingsR.string.memory_entry_content_hint))
                    }
                )
            },
            confirmButton = {
                OnePrimaryButton(
                    text = stringResource(R.string.button_confirm),
                    onClick = {
                        val trimmed = contentState.text.toString().trim()
                        // 与 memory_write 工具统一的单条限长
                        if (trimmed.length > MemoryLimits.MAX_ENTRY_CHARS) {
                            AppToastHost.showToast(tooLongText)
                            return@OnePrimaryButton
                        }
                        if (trimmed.isNotEmpty()) {
                            component.saveEntry(entry.copy(content = trimmed))
                        }
                        editingEntry = null
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.button_cancel),
                    onClick = { editingEntry = null },
                )
            }
        )
    }

    // 删除确认
    deletingEntry?.let { entry ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { deletingEntry = null },
            title = { Text(text = stringResource(SettingsR.string.memory_delete_confirm_title)) },
            text = {
                Text(
                    text = entry.content,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.button_confirm),
                    onClick = {
                        component.deleteEntry(entry.id)
                        deletingEntry = null
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.button_cancel),
                    onClick = { deletingEntry = null },
                )
            }
        )
    }

    // 清空 log 确认
    if (showClearLogConfirm) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showClearLogConfirm = false },
            title = { Text(text = stringResource(SettingsR.string.memory_clear_log_title)) },
            text = { Text(text = stringResource(SettingsR.string.memory_clear_log_message)) },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.button_confirm),
                    onClick = {
                        component.clearLog()
                        showClearLogConfirm = false
                        AppToastHost.showToast(logClearedText)
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.button_cancel),
                    onClick = { showClearLogConfirm = false },
                )
            }
        )
    }
}

@Composable
private fun MemoryEntryCard(
    entry: MemoryEntryEntity,
    metaText: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    OneBoxSectionCard {
        Text(
            text = entry.content,
            style = MaterialTheme.typography.bodyMedium,
            color = if (entry.enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(onClick = onEdit, showBackground = false) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.edit),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassIconButton(onClick = onDelete, showBackground = false) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassSwitch(
                checked = entry.enabled,
                onCheckedChange = onToggleEnabled,
            )
        }
    }
}
