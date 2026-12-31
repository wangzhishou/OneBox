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

package com.wanbaohe.setting.skill.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.database.ai.SkillImportValidator
import com.shifenmiao.database.ai.SkillLocalStore
import com.shifenmiao.database.ai.SkillUsagePolicy
import com.shifenmiao.database.ai.entity.SkillEntity
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.shareText
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.setting.skill.component.SkillManagementComponent
import com.wanbaohe.settings.R as SettingsR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

@Composable
fun SkillManagementScreen(
    component: SkillManagementComponent,
) {
    BaseScreen(
        title = stringResource(R.string.profile_item_ai_skill),
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
    ) {
        SkillManagementContent(
            component = component,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SkillManagementContent(
    component: SkillManagementComponent,
    modifier: Modifier = Modifier,
) {
    val globalEnabled by component.globalSkillsEnabled.collectAsState()
    val skills by component.skills.collectAsState()

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    // 删除确认状态（正文编辑在全屏详情页 Screen.SkillDetail）
    var deletingSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var showImportMenu by remember { mutableStateOf(false) }
    // 元数据弹窗：null 关闭；NON_NULL = 编辑该技能的 name/description（仅 LOCAL）
    var metadataDialogSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val importSuccessText = stringResource(SettingsR.string.skill_import_success)
    val importFailedText = stringResource(SettingsR.string.skill_import_failed)
    val bundledConflictText = stringResource(SettingsR.string.skill_import_bundled_conflict)
    val tooLargeText = stringResource(SettingsR.string.skill_import_too_large)
    val slugTooLongText = stringResource(SettingsR.string.skill_import_slug_too_long)
    val fileTooLargeText = stringResource(SettingsR.string.skill_import_file_too_large)
    val invalidNameText = stringResource(SettingsR.string.skill_metadata_invalid_name)
    val invalidDescText = stringResource(SettingsR.string.skill_metadata_invalid_description)
    val nameConflictText = stringResource(SettingsR.string.skill_metadata_name_conflict)

    // 导入结果（剪贴板 / 文件 / 新建共用）：拒绝原因 → 用户提示
    fun showImportResult(rejection: SkillImportValidator.Rejection?) {
        AppToastHost.showToast(
            when (rejection) {
                null -> importSuccessText
                SkillImportValidator.Rejection.BUNDLED_NAME_CONFLICT -> bundledConflictText
                SkillImportValidator.Rejection.BODY_TOO_LARGE -> tooLargeText
                SkillImportValidator.Rejection.SLUG_TOO_LONG -> slugTooLongText
                else -> importFailedText
            }
        )
    }

    // 从文件导入 SKILL.md（SAF）：IO 线程限量读取（超限按文件过大拒绝），
    // 读完后走与剪贴板相同的导入管线
    val fileImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    readTextCapped(input, SkillImportValidator.MAX_IMPORT_FILE_BYTES)
                }
            }.getOrNull()
            if (text == null) {
                withContext(Dispatchers.Main) {
                    AppToastHost.showToast(fileTooLargeText)
                }
            } else {
                component.importFromContent(text, ::showImportResult)
            }
        }
    }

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
                        text = stringResource(SettingsR.string.skill_global_switch_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(SettingsR.string.skill_global_switch_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GlassSwitch(
                    checked = globalEnabled,
                    onCheckedChange = { component.setGlobalSkillsEnabled(it) }
                )
            }
        }

        // ─── 技能列表 ───
        // 标题占满剩余宽度，操作收进两个图标按钮（新建 + 导入菜单），
        // 长文案下也不会互相挤压换行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OneBoxSectionHeader(
                    title = stringResource(SettingsR.string.skill_list_section),
                    supporting = stringResource(SettingsR.string.skill_list_supporting),
                )
            }
            GlassIconButton(
                onClick = { showCreateDialog = true },
                showBackground = false,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                    contentDescription = stringResource(SettingsR.string.skill_new),
                )
            }
            Box {
                GlassIconButton(
                    onClick = { showImportMenu = true },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.open_menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showImportMenu,
                    onDismissRequest = { showImportMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(text = stringResource(SettingsR.string.skill_import_clipboard))
                        },
                        onClick = {
                            showImportMenu = false
                            val clipText = clipboardManager.getText()?.text.orEmpty()
                            component.importFromContent(clipText, ::showImportResult)
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(text = stringResource(SettingsR.string.skill_import_file))
                        },
                        onClick = {
                            showImportMenu = false
                            fileImportLauncher.launch(
                                arrayOf("text/*", "text/markdown", "application/octet-stream")
                            )
                        }
                    )
                }
            }
        }

        if (skills.isEmpty()) {
            Text(
                text = stringResource(SettingsR.string.skill_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        skills.forEach { skill ->
            OneBoxSectionCard(onClick = { component.onNavigate(Screen.SkillDetail(skill.id)) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = skill.name,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = skill.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    GlassSwitch(
                        checked = skill.enabled,
                        onCheckedChange = { component.setSkillEnabled(skill, it) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
                ) {
                    SourceBadge(source = skill.source)
                    UsageBadge(frequency = component.usageFrequency(skill.useCount))
                    Spacer(modifier = Modifier.weight(1f))
                    // 元数据编辑（name/description）与删除仅 LOCAL；分享正文走系统分享
                    if (skill.source == SkillEntity.SOURCE_LOCAL) {
                        GlassIconButton(
                            onClick = { metadataDialogSkill = skill },
                            showBackground = false,
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                                contentDescription = stringResource(SettingsR.string.skill_edit_metadata_title),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GlassIconButton(
                            onClick = { deletingSkill = skill },
                            showBackground = false,
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    GlassIconButton(
                        onClick = { context.shareText(skill.body) },
                        showBackground = false,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                            contentDescription = stringResource(R.string.share_title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(OneBoxDesignSystem.sectionSpacing))
    }

    // 新建：先填 name/description 创建空正文技能，成功后直接跳进正文编辑器
    if (showCreateDialog) {
        SkillMetadataDialog(
            title = stringResource(SettingsR.string.skill_detail_title_new),
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, description ->
                val markdown = buildString {
                    appendLine("---")
                    appendLine("name: ${name.trim()}")
                    appendLine("description: ${description.trim()}")
                    appendLine("---")
                    appendLine()
                }
                component.importFromContent(markdown) { rejection ->
                    if (rejection == null) {
                        showCreateDialog = false
                        // 导入语义保证创建的 id 就是校验过的 name
                        component.onNavigate(Screen.SkillDetail(name.trim()))
                    } else {
                        showImportResult(rejection)
                    }
                }
            }
        )
    }

    // 元数据编辑（name/description，不动正文；slug 变更走事务内主键迁移）
    metadataDialogSkill?.let { skill ->
        SkillMetadataDialog(
            title = stringResource(SettingsR.string.skill_edit_metadata_title),
            initialName = skill.name,
            initialDescription = skill.description,
            onDismiss = { metadataDialogSkill = null },
            onConfirm = { name, description ->
                component.updateMetadata(skill, name, description) { result ->
                    when (result) {
                        SkillLocalStore.MetadataResult.SUCCESS,
                        SkillLocalStore.MetadataResult.NOT_EDITABLE ->
                            metadataDialogSkill = null

                        SkillLocalStore.MetadataResult.INVALID_NAME ->
                            AppToastHost.showToast(invalidNameText)

                        SkillLocalStore.MetadataResult.INVALID_DESCRIPTION ->
                            AppToastHost.showToast(invalidDescText)

                        SkillLocalStore.MetadataResult.NAME_CONFLICT ->
                            AppToastHost.showToast(nameConflictText)
                    }
                }
            }
        )
    }

    // 删除确认（仅 LOCAL 会触发）
    deletingSkill?.let { skill ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { deletingSkill = null },
            title = { Text(text = stringResource(SettingsR.string.skill_delete_confirm_title)) },
            text = { Text(text = skill.name) },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.button_confirm),
                    onClick = {
                        component.deleteSkill(skill)
                        deletingSkill = null
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.button_cancel),
                    onClick = { deletingSkill = null },
                )
            }
        )
    }
}

@Composable
private fun SourceBadge(source: String) {
    val (label, containerColor, contentColor) = when (source) {
        SkillEntity.SOURCE_BUNDLED -> Triple(
            stringResource(SettingsR.string.skill_source_bundled),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        SkillEntity.SOURCE_REMOTE -> Triple(
            stringResource(SettingsR.string.skill_source_remote),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )

        else -> Triple(
            stringResource(SettingsR.string.skill_source_local),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    Badge(text = label, containerColor = containerColor, contentColor = contentColor)
}

@Composable
private fun UsageBadge(frequency: SkillUsagePolicy.UsageFrequency) {
    val label = when (frequency) {
        SkillUsagePolicy.UsageFrequency.NEVER ->
            stringResource(SettingsR.string.skill_usage_never)

        SkillUsagePolicy.UsageFrequency.LOW ->
            stringResource(SettingsR.string.skill_usage_low)

        SkillUsagePolicy.UsageFrequency.REGULAR ->
            stringResource(SettingsR.string.skill_usage_regular)

        SkillUsagePolicy.UsageFrequency.HIGH ->
            stringResource(SettingsR.string.skill_usage_high)
    }
    Badge(
        text = label,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Badge(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Thin,
                color = containerColor,
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                borderWidth = 0.dp,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

/** 元数据弹窗（name/description 两字段）：失败保留输入，成功由调用方关闭 */
@Composable
private fun SkillMetadataDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String) -> Unit,
) {
    val nameState = remember(initialName) { TextFieldState(initialName) }
    val descriptionState = remember(initialDescription) { TextFieldState(initialDescription) }
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
            ) {
                GlassOutlinedTextField(
                    state = nameState,
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    placeholder = {
                        Text(text = stringResource(SettingsR.string.skill_name_hint))
                    }
                )
                GlassOutlinedTextField(
                    state = descriptionState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 160.dp),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 4),
                    placeholder = {
                        Text(text = stringResource(SettingsR.string.skill_description_hint))
                    }
                )
            }
        },
        confirmButton = {
            OnePrimaryButton(
                text = stringResource(R.string.button_confirm),
                onClick = { onConfirm(nameState.text.toString(), descriptionState.text.toString()) },
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.button_cancel),
                onClick = onDismiss,
            )
        }
    )
}

/** 限量读取文本：超过 [maxBytes] 返回 null（按文件过大拒绝），不全文读入后再校验 */
private fun readTextCapped(input: InputStream, maxBytes: Int): String? {
    val buffer = ByteArray(maxBytes + 1)
    var total = 0
    while (total <= maxBytes) {
        val read = input.read(buffer, total, maxBytes + 1 - total)
        if (read < 0) break
        total += read
    }
    if (total > maxBytes) return null
    return String(buffer, 0, total, Charsets.UTF_8)
}
