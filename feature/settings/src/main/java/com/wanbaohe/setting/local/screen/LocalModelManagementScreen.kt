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

package com.wanbaohe.setting.local.screen

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.localmodel.BoardGameModelSection
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.EngineFilterChip
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.setting.local.component.LocalModelFile
import com.wanbaohe.setting.local.component.LocalModelManagementComponent
import com.wanbaohe.setting.local.component.LocalModelRole
import com.wanbaohe.setting.local.component.ModelDownloadUiState
import com.wanbaohe.settings.R
import java.util.Locale
import kotlin.math.roundToInt
import com.shifenmiao.core.R as CoreR

@Composable
fun LocalModelManagementScreen(
    component: LocalModelManagementComponent,
) {
    BaseScreen(
        title = stringResource(CoreR.string.profile_item_local_models),
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
    ) {
        LocalModelManagementContent(
            component = component,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LocalModelManagementContent(
    component: LocalModelManagementComponent,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sections = remember(component) { component.boardGameModelSection.get().sections }
    val statuses by remember(sections) {
        kotlinx.coroutines.flow.combine(sections.map { it.installed }) { it.toList() }
    }.collectAsState(initial = emptyList())
    val installedGames = sections.filterIndexed { i, _ -> statuses.getOrNull(i) == true }
    val availableGames = sections.filterIndexed { i, _ -> statuses.getOrNull(i) == false }
    val downloadedModels by component.downloadedModels.collectAsState()
    val downloadStates by component.downloadStates.collectAsState()
    val isImporting by component.isImporting.collectAsState()
    val currentEngine by component.currentAIEngine.collectAsState()
    val isChatModelSupported = component.isChatModelSupported

    // 切回本地 Tab 或页面重新组合时主动校准磁盘列表，防止跨页面删除后残留旧卡片
    LaunchedEffect(component) {
        component.refreshDownloadedModels()
    }

    var deletingModel by remember { mutableStateOf<LocalModelFile?>(null) }
    var pendingOverwriteUri by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var pendingActivateModel by remember { mutableStateOf<LocalModelFile?>(null) }

    val currentChatModelName = currentEngine
        .takeIf { it.requestProtocol == com.shifenmiao.model.ai.AiRequestProtocol.LOCAL_ON_DEVICE }
        ?.model?.name

    val recommendedByFileName = remember(component.recommendedModels) {
        component.recommendedModels.associateBy { it.fileName.lowercase() }
    }

    val availableModels = remember(component.recommendedModels, downloadedModels) {
        val installedNames = downloadedModels.mapTo(hashSetOf()) { it.fileName.lowercase() }
        component.recommendedModels.filterNot { it.fileName.lowercase() in installedNames }
    }

    fun handleImportResult(result: LocalModelManagementComponent.ImportResult, uri: Uri) {
        when (result) {
            is LocalModelManagementComponent.ImportResult.Success -> {
                if (result.model.supportsChat) {
                    pendingActivateModel = result.model
                } else {
                    AppToastHost.showToast(R.string.local_models_import_success)
                }
            }

            LocalModelManagementComponent.ImportResult.Failed ->
                AppToastHost.showToast(R.string.local_models_import_failed)

            is LocalModelManagementComponent.ImportResult.InvalidFormat ->
                AppToastHost.showToast(R.string.local_models_import_invalid_format)

            LocalModelManagementComponent.ImportResult.InsufficientSpace ->
                AppToastHost.showToast(R.string.local_models_import_insufficient_space)

            is LocalModelManagementComponent.ImportResult.AlreadyExists ->
                pendingOverwriteUri = uri to result.fileName
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            component.importModel(uri, overwrite = false) { result ->
                handleImportResult(result, uri)
            }
        }
    }

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

    LazyColumn(
        cacheWindow = cacheWindow,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = AppTheme.dimens.pageHorizontal,
            end = AppTheme.dimens.pageHorizontal,
            top = OneBoxDesignSystem.microSpacing,
            bottom = OneBoxDesignSystem.sectionSpacing,
        ),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing),
    ) {
        // ─── 1. 顶部置顶：从文件导入自有模型（仅开放端侧聊天的渠道展示） ───
        if (isChatModelSupported) {
            item(key = "section_import", contentType = "import_card") {
                OneBoxSectionCard {
                    OneBoxSectionHeader(
                        title = stringResource(R.string.local_models_import_section),
                        supporting = stringResource(R.string.local_models_import_supporting),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isImporting) {
                            GlassLinearProgressIndicator(modifier = Modifier.weight(1f))
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        EngineFilterChip(
                            text = stringResource(R.string.local_models_import_button),
                            isSelected = true,
                            onClick = {
                                if (!isImporting) {
                                    runCatching { importLauncher.launch(arrayOf("*/*")) }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.LineUploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }
            }
        }

        // ─── 2. 已安装 / 已下载（紧随顶部，直接查看与切换） ───
        item(key = "header_downloaded", contentType = "section_header") {
            OneBoxSectionCard {
                OneBoxSectionHeader(
                    title = stringResource(R.string.local_models_downloaded_section),
                    supporting = stringResource(
                        if (isChatModelSupported) {
                            R.string.local_models_downloaded_supporting
                        } else {
                            R.string.local_models_downloaded_supporting_no_chat
                        }
                    ),
                )
            }
        }
        if (downloadedModels.isEmpty() && installedGames.isEmpty()) {
            item(key = "downloaded_empty", contentType = "empty_hint") {
                Text(
                    text = stringResource(
                        if (isChatModelSupported) {
                            R.string.local_models_empty
                        } else {
                            R.string.local_models_empty_no_chat
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        } else {
            items(
                items = downloadedModels,
                key = { "installed_${it.fileName}" },
                contentType = { "installed_card" },
            ) { model ->
                val matchedRecommended = recommendedByFileName[model.fileName.lowercase()]
                val displayName = matchedRecommended?.let { stringResource(it.displayNameRes) }
                    ?: model.modelName
                DownloadedModelCard(
                    displayName = displayName,
                    fileName = model.fileName,
                    role = model.role,
                    sizeText = Formatter.formatShortFileSize(context, model.sizeBytes),
                    supportsChat = model.supportsChat,
                    isCurrentChatModel = model.supportsChat &&
                        currentChatModelName.equals(model.modelName, ignoreCase = true),
                    onSetAsChatModel = {
                        component.setAsChatModel(model) { success ->
                            AppToastHost.showToast(
                                if (success) R.string.local_models_set_success
                                else R.string.local_models_set_failed
                            )
                        }
                    },
                    onDelete = { deletingModel = model },
                )
            }
        }

        items(installedGames, key = { "board_game_installed_${it.key}" }, contentType = { "installed_card" }) {
            BoardGameCard(it, installed = true)
        }

        // ─── 3. 推荐下载 ───
        if (availableModels.isNotEmpty() || availableGames.isNotEmpty()) {
            item(key = "header_recommended", contentType = "section_header") {
                OneBoxSectionCard {
                    OneBoxSectionHeader(
                        title = stringResource(R.string.local_models_recommended_section),
                        supporting = stringResource(
                            if (isChatModelSupported) {
                                R.string.local_models_recommended_supporting
                            } else {
                                R.string.local_models_recommended_supporting_no_chat
                            }
                        ),
                    )
                }
            }
        }
        items(availableGames, key = { "board_game_download_${it.key}" }, contentType = { "recommended_card" }) {
            BoardGameCard(it, installed = false)
        }
        items(
            items = availableModels,
            key = { "recommended_${it.fileName}" },
            contentType = { "recommended_card" },
        ) { model ->
            RecommendedModelCard(
                title = stringResource(model.displayNameRes),
                badge = modelRoleLabel(model.role),
                description = stringResource(model.descriptionRes),
                size = model.sizeLabel,
                downloadState = downloadStates[model.fileName],
                onDownload = { component.startDownload(model) },
                onCancel = { component.cancelDownload(model.fileName) },
            )
        }
    }

    // 导入成功：一键设为当前对话模型
    pendingActivateModel?.let { model ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { pendingActivateModel = null },
            title = { Text(text = stringResource(R.string.local_models_import_success)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.local_models_import_activate_message,
                        model.modelName,
                    )
                )
            },
            confirmButton = {
                OnePrimaryButton(
                    text = stringResource(R.string.local_models_set_as_chat_model),
                    leadingIcon = Icons.Outlined.LineCheckCircleOutline,
                    onClick = {
                        component.setAsChatModel(model) { success ->
                            AppToastHost.showToast(
                                if (success) R.string.local_models_set_success
                                else R.string.local_models_set_failed
                            )
                        }
                        pendingActivateModel = null
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(R.string.ai_engine_set_default_later),
                    leadingIcon = Icons.Outlined.LineClose,
                    onClick = { pendingActivateModel = null },
                )
            },
        )
    }

    // 删除确认
    deletingModel?.let { model ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { deletingModel = null },
            title = { Text(text = stringResource(R.string.local_models_delete_confirm_title)) },
            text = {
                Text(text = stringResource(R.string.local_models_delete_confirm_message, model.fileName))
            },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(CoreR.string.button_confirm),
                    leadingIcon = Icons.Outlined.LineDeleteOutline,
                    onClick = {
                        component.deleteModel(model) { success, revertedChatModel ->
                            when {
                                !success -> AppToastHost.showToast(R.string.local_models_delete_failed)
                                revertedChatModel ->
                                    AppToastHost.showToast(R.string.local_models_chat_model_reverted)
                            }
                        }
                        deletingModel = null
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(CoreR.string.button_cancel),
                    leadingIcon = Icons.Outlined.LineClose,
                    onClick = { deletingModel = null },
                )
            },
        )
    }

    // 导入覆盖确认
    pendingOverwriteUri?.let { (uri, fileName) ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { pendingOverwriteUri = null },
            title = { Text(text = stringResource(R.string.local_models_import_overwrite_title)) },
            text = {
                Text(text = stringResource(R.string.local_models_import_overwrite_message, fileName))
            },
            confirmButton = {
                OnePrimaryButton(
                    text = stringResource(CoreR.string.button_confirm),
                    leadingIcon = Icons.Outlined.LineUploadFile,
                    onClick = {
                        component.importModel(uri, overwrite = true) { result ->
                            handleImportResult(result, uri)
                        }
                        pendingOverwriteUri = null
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(CoreR.string.button_cancel),
                    leadingIcon = Icons.Outlined.LineClose,
                    onClick = { pendingOverwriteUri = null },
                )
            },
        )
    }
}

@Composable
private fun modelRoleLabel(role: LocalModelRole): String {
    val labelRes = when (role) {
        LocalModelRole.CHAT -> R.string.local_models_role_chat
        LocalModelRole.TRANSLATION -> R.string.local_models_role_translation
        LocalModelRole.ASR -> R.string.local_models_role_asr
        LocalModelRole.CUTOUT -> R.string.local_models_role_cutout
    }
    return stringResource(labelRes)
}

@Composable
private fun ModelRoleBadge(label: String) {
    Box(
        modifier = Modifier
            .glassBackground(
                style = GlassStyle.Thin,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = ThemeCorners(50),
                borderWidth = 0.dp,
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecommendedModelCard(
    title: String,
    badge: String,
    description: String,
    size: String,
    downloadState: ModelDownloadUiState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    OneBoxSectionCard {
        ModelRow(title, badge, description, size) {
            when {
                downloadState?.isDownloading == true -> GlassTextButton(
                    onClick = onCancel,
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(text = stringResource(R.string.local_models_cancel))
                }

                downloadState?.isFailed == true -> EngineFilterChip(
                    text = stringResource(R.string.local_models_retry),
                    isSelected = false,
                    onClick = onDownload,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LineRestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )

                else -> EngineFilterChip(
                    text = stringResource(R.string.local_models_download),
                    isSelected = false,
                    onClick = onDownload,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LineDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
        if (downloadState?.isDownloading == true) {
            val progress = downloadState.progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (progress != null) {
                    GlassLinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%d%%", (progress * 100).roundToInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    GlassLinearProgressIndicator(modifier = Modifier.weight(1f))
                }
            }
        }
        if (downloadState?.isFailed == true) {
            Text(
                text = stringResource(R.string.local_models_download_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadedModelCard(
    displayName: String,
    fileName: String,
    role: LocalModelRole,
    sizeText: String,
    supportsChat: Boolean,
    isCurrentChatModel: Boolean,
    onSetAsChatModel: () -> Unit,
    onDelete: () -> Unit,
) {
    OneBoxSectionCard {
        ModelRow(
            title = displayName,
            badge = modelRoleLabel(role),
            description = fileName.takeUnless { it == displayName },
            size = sizeText,
        ) { DeleteModelButton(onDelete) }
        if (supportsChat) {
            if (isCurrentChatModel) {
                Text(
                    text = stringResource(R.string.local_models_current_chat_model),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                EngineFilterChip(
                    text = stringResource(R.string.local_models_set_as_chat_model),
                    isSelected = false,
                    onClick = onSetAsChatModel,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LineCheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun DeleteModelButton(onDelete: () -> Unit) {
    GlassTextButton(
        onClick = onDelete,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.error,
    ) {
        Icon(
            imageVector = Icons.Outlined.LineDeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(text = stringResource(R.string.local_models_delete))
    }
}

@Composable
private fun BoardGameCard(section: BoardGameModelSection, installed: Boolean) {
    section.Content { model ->
        if (installed) {
            OneBoxSectionCard {
                ModelRow(model.title, model.badge, model.description, model.size) {
                    DeleteModelButton(model.onDelete)
                }
            }
        } else {
            RecommendedModelCard(
                title = model.title,
                badge = model.badge,
                description = model.description,
                size = model.size,
                downloadState = model.progress?.let { ModelDownloadUiState(isDownloading = true, progress = it) },
                onDownload = model.onDownload,
                onCancel = model.onCancel,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModelRow(
    title: String,
    badge: String,
    description: String?,
    size: String,
    action: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ModelRoleBadge(badge)
            }
            if (description != null) Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = size,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        action()
    }
}
