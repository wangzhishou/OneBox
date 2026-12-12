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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.EngineFilterChip
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUploadFile
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.setting.local.component.LocalModelFile
import com.wanbaohe.setting.local.component.LocalModelManagementComponent
import com.wanbaohe.setting.local.component.LocalModelRole
import com.wanbaohe.setting.local.component.ModelDownloadUiState
import com.wanbaohe.setting.local.component.RecommendedLocalModel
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

@Composable
fun LocalModelManagementContent(
    component: LocalModelManagementComponent,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val downloadedModels by component.downloadedModels.collectAsState()
    val downloadStates by component.downloadStates.collectAsState()
    val isImporting by component.isImporting.collectAsState()
    val currentEngine by component.currentAIEngine.collectAsState()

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

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = OneBoxDesignSystem.screenPadding,
            end = OneBoxDesignSystem.screenPadding,
            top = OneBoxDesignSystem.microSpacing,
            bottom = OneBoxDesignSystem.sectionSpacing,
        ),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing),
    ) {
        // ─── 1. 顶部置顶：从文件导入自有模型（1 步直达） ───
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
                        LinearProgressIndicator(modifier = Modifier.weight(1f))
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

        // ─── 2. 已安装 / 已下载（紧随顶部，直接查看与切换） ───
        item(key = "header_downloaded", contentType = "section_header") {
            OneBoxSectionCard {
                OneBoxSectionHeader(
                    title = stringResource(R.string.local_models_downloaded_section),
                    supporting = stringResource(R.string.local_models_downloaded_supporting),
                )
            }
        }
        if (downloadedModels.isEmpty()) {
            item(key = "downloaded_empty", contentType = "empty_hint") {
                Text(
                    text = stringResource(R.string.local_models_empty),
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

        // ─── 3. 推荐下载 ───
        item(key = "header_recommended", contentType = "section_header") {
            OneBoxSectionCard {
                OneBoxSectionHeader(
                    title = stringResource(R.string.local_models_recommended_section),
                    supporting = stringResource(R.string.local_models_recommended_supporting),
                )
            }
        }
        items(
            items = component.recommendedModels,
            key = { "recommended_${it.fileName}" },
            contentType = { "recommended_card" },
        ) { model ->
            RecommendedModelCard(
                model = model,
                isDownloaded = downloadedModels.any { it.fileName.equals(model.fileName, ignoreCase = true) },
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
                TextButton(
                    onClick = {
                        component.deleteModel(model) { success, revertedChatModel ->
                            when {
                                !success -> AppToastHost.showToast(R.string.local_models_delete_failed)
                                revertedChatModel ->
                                    AppToastHost.showToast(R.string.local_models_chat_model_reverted)
                            }
                        }
                        deletingModel = null
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(CoreR.string.button_confirm),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingModel = null }) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(CoreR.string.button_cancel))
                }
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
                TextButton(
                    onClick = {
                        component.importModel(uri, overwrite = true) { result ->
                            handleImportResult(result, uri)
                        }
                        pendingOverwriteUri = null
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineUploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(CoreR.string.button_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverwriteUri = null }) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(CoreR.string.button_cancel))
                }
            },
        )
    }
}

@Composable
private fun ModelRoleBadge(role: LocalModelRole) {
    val labelRes = when (role) {
        LocalModelRole.CHAT -> R.string.local_models_role_chat
        LocalModelRole.TRANSLATION -> R.string.local_models_role_translation
        LocalModelRole.ASR -> R.string.local_models_role_asr
        LocalModelRole.CUTOUT -> R.string.local_models_role_cutout
    }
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
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun RecommendedModelCard(
    model: RecommendedLocalModel,
    isDownloaded: Boolean,
    downloadState: ModelDownloadUiState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    OneBoxSectionCard {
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(model.displayNameRes),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModelRoleBadge(role = model.role)
                }
                Text(
                    text = stringResource(model.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = model.sizeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                isDownloaded -> Text(
                    text = stringResource(R.string.local_models_downloaded),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )

                downloadState?.isDownloading == true -> TextButton(onClick = onCancel) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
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
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%d%%", (progress * 100).roundToInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.weight(1f))
                }
            }
        }
        if (downloadState?.isFailed == true) {
            Text(
                text = stringResource(R.string.local_models_download_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModelRoleBadge(role = role)
                }
                Text(
                    text = if (displayName == fileName) sizeText else "$fileName · $sizeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                !supportsChat -> Spacer(modifier = Modifier.weight(1f))
                isCurrentChatModel -> Text(
                    text = stringResource(R.string.local_models_current_chat_model),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )

                else -> {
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
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            TextButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.local_models_delete),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}
