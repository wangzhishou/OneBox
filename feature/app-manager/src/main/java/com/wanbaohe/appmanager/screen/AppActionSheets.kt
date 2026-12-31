/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.appmanager.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLaunchEntry
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.appmanager.R
import com.wanbaohe.appmanager.data.AppIconCache
import com.wanbaohe.appmanager.domain.AppExtraInfo
import com.wanbaohe.appmanager.domain.AppSortOption
import com.wanbaohe.appmanager.domain.InstalledAppInfo
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
internal fun AppActionBottomSheet(
    app: InstalledAppInfo?,
    iconCache: AppIconCache,
    onDismiss: () -> Unit,
    onCopyText: (String) -> Unit,
    onOpenApp: (InstalledAppInfo) -> Unit,
    onExtractApk: (InstalledAppInfo) -> Unit,
    onShareApp: (InstalledAppInfo) -> Unit,
    onExtractIcon: (InstalledAppInfo) -> Unit,
    onShowAppInfo: (InstalledAppInfo) -> Unit,
    onOpenSystemDetails: (InstalledAppInfo) -> Unit,
    onUninstallApp: (InstalledAppInfo) -> Unit,
    onOpenArchitecture: (InstalledAppInfo) -> Unit,
) {
    // 保留最近一次非空数据：退场动画或跳转外部 Activity 期间内容不塌陷，避免高度骤变触发 anchor 重算打断 hide()
    var renderedApp by remember { mutableStateOf(app) }
    if (app != null) {
        renderedApp = app
    }
    val current = renderedApp ?: return

    EnhancedModalBottomSheet(
        visible = app != null,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // 顶部应用摘要
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onCopyText(current.packageName) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppIcon(
                    packageName = current.packageName,
                    iconCache = iconCache,
                    size = 52.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = current.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = current.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildString {
                        append("v")
                        append(current.versionName)
                        append(" · ")
                        append(AppManagerFormatters.formatBytes(current.apkSizeBytes))
                        if (current.isSplitApk) {
                            append(" · ")
                            append(stringResource(R.string.app_manager_split_apk_count, current.splitCount))
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            SheetActionItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLaunchEntry,
                label = stringResource(R.string.app_manager_action_open),
                onClick = { onOpenApp(current) },
            )
            SheetActionItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArchive,
                label = if (current.isSplitApk) {
                    stringResource(R.string.app_manager_action_extract_apks)
                } else {
                    stringResource(R.string.app_manager_action_extract_apk)
                },
                onClick = { onExtractApk(current) },
            )
            SheetActionItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                label = stringResource(R.string.app_manager_action_share),
                onClick = { onShareApp(current) },
            )
            SheetActionItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage,
                label = stringResource(R.string.app_manager_action_extract_icon),
                onClick = { onExtractIcon(current) },
            )
            SheetActionItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo,
                label = stringResource(R.string.app_manager_action_info),
                onClick = { onShowAppInfo(current) },
            )
            SheetActionItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
                label = stringResource(R.string.app_manager_action_system_details),
                onClick = { onOpenSystemDetails(current) },
            )
            if (current.canUninstall) {
                SheetActionItem(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteOutline,
                    label = stringResource(R.string.app_manager_action_uninstall),
                    tint = MaterialTheme.colorScheme.error,
                    onClick = { onUninstallApp(current) },
                )
            }

            Spacer(Modifier.height(8.dp))

            // 底部高亮架构解析入口卡
            GlassCard(
                onClick = { onOpenArchitecture(current) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                style = GlassStyle.Thick,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkupLayers,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_manager_arch_analysis),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.app_manager_arch_analysis_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = if (tint == MaterialTheme.colorScheme.onSurface) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                tint
            },
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun AppInfoBottomSheet(
    app: InstalledAppInfo?,
    extra: AppExtraInfo?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    var renderedApp by remember { mutableStateOf(app) }
    var renderedExtra by remember { mutableStateOf(extra) }
    if (app != null) {
        renderedApp = app
        renderedExtra = extra
    }
    val current = renderedApp ?: return
    val currentExtra = if (app != null) extra else renderedExtra

    EnhancedModalBottomSheet(
        visible = app != null,
        onDismiss = { if (!it) onDismiss() },
        title = current.appName,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_package),
                value = current.packageName,
                onCopy = onCopyText,
            )
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_version),
                value = "${current.versionName} (${current.versionCode})",
                onCopy = onCopyText,
            )
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_sdk),
                value = "minSdk ${current.minSdk} · targetSdk ${current.targetSdk}",
                onCopy = onCopyText,
            )
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_apk_size),
                value = if (current.isSplitApk) {
                    "${AppManagerFormatters.formatBytes(current.apkSizeBytes)} (${stringResource(R.string.app_manager_split_apk_count, current.splitCount)})"
                } else {
                    AppManagerFormatters.formatBytes(current.apkSizeBytes)
                },
                onCopy = onCopyText,
            )
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_install_time),
                value = AppManagerFormatters.formatTimestamp(current.firstInstallTime),
                onCopy = onCopyText,
            )
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_update_time),
                value = AppManagerFormatters.formatTimestamp(current.lastUpdateTime),
                onCopy = onCopyText,
            )
            current.installerPackageName?.takeIf { it.isNotBlank() }?.let { installer ->
                InfoCopyRow(
                    label = stringResource(R.string.app_manager_info_installer),
                    value = installer,
                    onCopy = onCopyText,
                )
            }
            InfoCopyRow(
                label = stringResource(R.string.app_manager_info_uid),
                value = current.uid.toString(),
                onCopy = onCopyText,
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            } else if (currentExtra != null) {
                if (currentExtra.sha256Signatures.isNotEmpty()) {
                    InfoCopyRow(
                        label = stringResource(R.string.app_manager_info_sha256),
                        value = currentExtra.sha256Signatures.first(),
                        onCopy = onCopyText,
                    )
                }
                if (currentExtra.sha1Signatures.isNotEmpty()) {
                    InfoCopyRow(
                        label = stringResource(R.string.app_manager_info_sha1),
                        value = currentExtra.sha1Signatures.first(),
                        onCopy = onCopyText,
                    )
                }
                if (currentExtra.apkFiles.isNotEmpty()) {
                    InfoCopyRow(
                        label = stringResource(R.string.app_manager_info_apk_paths, currentExtra.apkFiles.size),
                        value = currentExtra.apkFiles.joinToString("\n") {
                            "${it.fileName} (${AppManagerFormatters.formatBytes(it.sizeBytes)})"
                        },
                        onCopy = {
                            onCopyText(currentExtra.apkFiles.joinToString("\n") { it.path })
                        },
                    )
                }
                currentExtra.nativeLibraryDir?.takeIf { it.isNotBlank() }?.let { dir ->
                    InfoCopyRow(
                        label = stringResource(R.string.app_manager_info_native_dir),
                        value = dir,
                        onCopy = onCopyText,
                    )
                }
                if (currentExtra.requestedPermissions.isNotEmpty()) {
                    val grantedCount = currentExtra.requestedPermissions.count { it.isGranted }
                    Text(
                        text = stringResource(
                            R.string.app_manager_info_permissions_header,
                            currentExtra.requestedPermissions.size,
                            grantedCount,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                    )
                    currentExtra.requestedPermissions.forEach { perm ->
                        GlassCard(
                            onClick = { onCopyText(perm.name) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            style = GlassStyle.Thin,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = perm.name.removePrefix("android.permission."),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                if (perm.isGranted) {
                                    TonalTagPill(
                                        text = stringResource(R.string.app_manager_permission_granted),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppSortBottomSheet(
    visible: Boolean,
    selectedOption: AppSortOption,
    onSelect: (AppSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.app_manager_sort_title),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val options = listOf(
                AppSortOption.SIZE_DESC to R.string.app_manager_sort_size_desc,
                AppSortOption.NAME_ASC to R.string.app_manager_sort_name_asc,
                AppSortOption.UPDATE_TIME_DESC to R.string.app_manager_sort_update_desc,
                AppSortOption.INSTALL_TIME_DESC to R.string.app_manager_sort_install_desc,
            )
            options.forEach { (option, labelRes) ->
                val isSelected = option == selectedOption
                GlassCard(
                    onClick = { onSelect(option) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    style = if (isSelected) GlassStyle.Thick else GlassStyle.Regular,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ),
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
