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

package com.wanbaohe.profile.screen

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.utils.humanFileSize
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExposurePlus1
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.base.ui.ConfirmDialog
import com.wanbaohe.core.storage.StorageTier
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.other.ToastDuration
import com.wanbaohe.profile.clearspace.component.ClearSpaceComponent
import com.wanbaohe.profile.clearspace.model.ClearSpaceTab
import com.wanbaohe.profile.clearspace.model.PhotoCategory
import com.wanbaohe.profile.clearspace.model.PhotoSlimResult
import com.wanbaohe.profile.clearspace.ui.PhotoSelectionActionBar
import com.wanbaohe.profile.clearspace.ui.appStorageItems
import com.wanbaohe.profile.clearspace.ui.directoryLabel
import com.wanbaohe.profile.clearspace.ui.photoCleanerItems
import kotlinx.coroutines.launch

/**
 * 独立的「存储空间清理」页：
 * - 应用存储 Tab：基于 `AppStorageRegistry` 展示设备空间概览、按四层分区统计与按项安全清理。
 * - 相册瘦身 Tab：离线扫描重复连拍、超大原图与截屏，支持 WebP 无损感瘦身与系统 30 天回收站。
 */
@Composable
fun ClearSpaceScreen(
    component: ClearSpaceComponent,
    modifier: Modifier = Modifier,
) {
    val state by component.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val pendingSlimResult = remember { mutableStateOf<PhotoSlimResult?>(null) }

    val showToast: (String) -> Unit = { message ->
        scope.launch {
            AppToastHost.showToast(
                message = message,
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExposurePlus1,
                duration = ToastDuration.Long,
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        component.onPhotoPermissionResult()
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val ok = result.resultCode == Activity.RESULT_OK
        val slimResult = pendingSlimResult.value
        pendingSlimResult.value = null
        component.onTrashCompleted(ok)
        if (ok) {
            val message = if (slimResult != null) {
                appContext.getString(
                    R.string.clear_space_photo_slim_done,
                    slimResult.slimmedCount,
                    humanFileSize(slimResult.savedBytes),
                )
            } else {
                appContext.getString(R.string.clear_space_photo_trash_done)
            }
            showToast(message)
        }
    }

    // ── 确认弹窗 ───────────────────────────────────────────────────────────
    if (state.pendingConfirmAllCaches) {
        val visible = remember { mutableStateOf(true) }
        val cacheLabel = stringResource(R.string.clear_space_tier_cache)
        ConfirmDialog(
            title = stringResource(R.string.clear_space_confirm_dir_title, cacheLabel),
            message = stringResource(R.string.clear_space_confirm_dir_message),
            confirmButtonText = stringResource(id = R.string.button_confirm),
            dismissButtonText = stringResource(id = R.string.button_cancel),
            onConfirm = {
                component.confirmClearAllCaches { freed ->
                    val text = if (freed > 0L) {
                        appContext.getString(R.string.clear_space_toast_freed, humanFileSize(freed))
                    } else {
                        appContext.getString(R.string.clear_space_toast_nothing_to_clear)
                    }
                    showToast(text)
                }
            },
            onDismiss = component::dismissConfirmDialog,
            showDialog = visible,
        )
    }

    state.pendingConfirmDirectory?.let { targetDir ->
        val visible = remember(targetDir) { mutableStateOf(true) }
        val label = directoryLabel(targetDir)
        ConfirmDialog(
            title = stringResource(R.string.clear_space_confirm_dir_title, label),
            message = stringResource(R.string.clear_space_confirm_dir_message),
            confirmButtonText = stringResource(id = R.string.button_confirm),
            dismissButtonText = stringResource(id = R.string.button_cancel),
            onConfirm = {
                component.confirmClearDirectory(targetDir) { freed ->
                    val text = if (freed > 0L) {
                        appContext.getString(R.string.clear_space_toast_freed, humanFileSize(freed))
                    } else {
                        appContext.getString(R.string.clear_space_toast_nothing_to_clear)
                    }
                    showToast(text)
                }
            },
            onDismiss = component::dismissConfirmDialog,
            showDialog = visible,
        )
    }

    state.pendingConfirmTier?.let { targetTier ->
        val visible = remember(targetTier) { mutableStateOf(true) }
        val label = when (targetTier) {
            StorageTier.RESOURCES -> stringResource(R.string.clear_space_tier_resources)
            StorageTier.MODELS -> stringResource(R.string.clear_space_tier_models)
            else -> stringResource(R.string.clear_space_tier_cache)
        }
        ConfirmDialog(
            title = stringResource(R.string.clear_space_confirm_dir_title, label),
            message = stringResource(R.string.clear_space_confirm_dir_message),
            confirmButtonText = stringResource(id = R.string.button_confirm),
            dismissButtonText = stringResource(id = R.string.button_cancel),
            onConfirm = {
                component.confirmClearTier(targetTier) { freed ->
                    val text = if (freed > 0L) {
                        appContext.getString(R.string.clear_space_toast_freed, humanFileSize(freed))
                    } else {
                        appContext.getString(R.string.clear_space_toast_nothing_to_clear)
                    }
                    showToast(text)
                }
            },
            onDismiss = component::dismissConfirmDialog,
            showDialog = visible,
        )
    }

    BaseScreen(
        modifier = modifier,
        title = stringResource(R.string.clear_space_title),
        onGoBack = component.onGoBack,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部两栏切换（应用存储 / 相册瘦身）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassFilterChip(
                    selected = state.selectedTab == ClearSpaceTab.APP_STORAGE,
                    onClick = { component.selectTab(ClearSpaceTab.APP_STORAGE) },
                    glassBorderWidth = 0.dp,
                    label = { Text(stringResource(R.string.clear_space_tab_app)) },
                )
                GlassFilterChip(
                    selected = state.selectedTab == ClearSpaceTab.PHOTO_CLEANER,
                    onClick = { component.selectTab(ClearSpaceTab.PHOTO_CLEANER) },
                    glassBorderWidth = 0.dp,
                    label = { Text(stringResource(R.string.clear_space_tab_photos)) },
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state.selectedTab) {
                    ClearSpaceTab.APP_STORAGE -> {
                        appStorageItems(
                            snapshot = state.appSnapshot,
                            isLoading = state.isLoadingAppStorage,
                            clearingKey = state.clearingKey,
                            onClearAllCaches = component::requestConfirmAllCaches,
                            onClearDirectory = component::requestConfirmDirectory,
                            onClearTier = component::requestConfirmTier,
                            onOpenLocalModels = component::openLocalModelManagement,
                        )
                    }

                    ClearSpaceTab.PHOTO_CLEANER -> {
                        photoCleanerItems(
                            hasPermission = state.hasPhotoPermission,
                            isScanning = state.isScanningPhotos,
                            scanProgress = state.photoScanProgress,
                            summary = state.photoSummary,
                            selectedCategory = state.selectedPhotoCategory,
                            selectedIds = state.selectedPhotoIds,
                            onRequestPermission = {
                                permissionLauncher.launch(component.requiredImagePermission)
                            },
                            onStartScan = component::startPhotoScan,
                            onSelectCategory = component::selectPhotoCategory,
                            onTogglePhoto = component::togglePhotoSelection,
                            onSelectAll = component::selectAllInCurrentCategory,
                            onClearSelection = component::clearPhotoSelection,
                        )
                    }
                }
            }

            if (state.selectedTab == ClearSpaceTab.PHOTO_CLEANER && state.selectedPhotoIds.isNotEmpty()) {
                PhotoSelectionActionBar(
                    selectedCount = state.selectedPhotoIds.size,
                    selectedBytes = state.selectedPhotosBytes,
                    showSlimAction = state.selectedPhotoCategory != PhotoCategory.DUPLICATES,
                    isSlimming = state.isSlimmingPhotos,
                    slimProgress = state.slimProgress,
                    onTrashClick = {
                        val sender = component.buildTrashIntentSenderForSelection()
                        if (sender != null) {
                            trashLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        } else {
                            showToast(appContext.getString(R.string.clear_space_photo_trash_unsupported))
                        }
                    },
                    onSlimClick = {
                        component.slimSelectedPhotos { result ->
                            if (result.slimmedCount > 0) {
                                val sender = component.buildTrashIntentSender(result.originalUrisToTrash)
                                if (sender != null) {
                                    pendingSlimResult.value = result
                                    trashLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                } else {
                                    showToast(appContext.getString(R.string.clear_space_photo_trash_unsupported))
                                }
                            } else {
                                showToast(appContext.getString(R.string.clear_space_photo_slim_skipped))
                            }
                        }
                    },
                )
            }
        }
    }
}
