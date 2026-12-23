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

package com.shifenmiao.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.data.workspace.ActiveWorkspaceInfo
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolderCustom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton

/**
 * 输入框上方展示当前 Agent 工作目录的轻量胶囊指示条。
 * 点击打开工作目录选择器 BottomSheet。
 */
@Composable
fun WorkspaceIndicatorPill(
    workspace: ActiveWorkspaceInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val needsPermission = workspace.needsPermission
    val isReadOnly = !workspace.hasWriteAccess && workspace.hasReadAccess
    val containerColor = when {
        needsPermission -> MaterialTheme.colorScheme.errorContainer
        isReadOnly -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        needsPermission -> MaterialTheme.colorScheme.onErrorContainer
        isReadOnly -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val statusDotColor = when {
        needsPermission -> MaterialTheme.colorScheme.error
        isReadOnly -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val leadingIcon = when {
        needsPermission -> Icons.Outlined.LineLock
        workspace.isDefault -> Icons.Outlined.LineFolder
        else -> Icons.Outlined.LineFolderCustom
    }
    val statusText = when {
        needsPermission -> stringResource(R.string.ai_workspace_status_needs_permission)
        isReadOnly -> stringResource(R.string.ai_workspace_status_read_only)
        else -> stringResource(R.string.ai_workspace_status_writable)
    }

    GlassSurface(
        onClick = onClick,
        modifier = modifier,
        shape = ThemeCorners(12.dp),
        color = containerColor,
        contentColor = contentColor,
        style = GlassStyle.Regular,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = workspace.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(statusDotColor),
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Outlined.LineExpandMore,
                contentDescription = stringResource(R.string.ai_workspace_select_title),
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * 工作目录选择器底部面板：整合默认工作目录、文件浏览器最近文件夹与系统 SAF 授权选择器。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceSelectorSheet(
    visible: Boolean,
    activeWorkspace: ActiveWorkspaceInfo,
    defaultWorkspace: ActiveWorkspaceInfo,
    recentFolders: List<RecentAccessEntity>,
    inspectUri: (String) -> ActiveWorkspaceInfo,
    onSelectDefault: () -> Unit,
    onSelectRecent: (RecentAccessEntity, ActiveWorkspaceInfo) -> Unit,
    onPickNewFolder: () -> Unit,
    onOpenFileBrowser: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dedupedRecents = remember(recentFolders, defaultWorkspace.uri) {
        recentFolders
            .filter { it.uri.isNotBlank() && it.uri != defaultWorkspace.uri }
            .distinctBy { it.uri }
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { isVisible ->
            if (!isVisible) onDismiss()
        },
        title = stringResource(R.string.ai_workspace_select_title),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 默认工作目录
            Text(
                text = stringResource(R.string.ai_workspace_section_default),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            WorkspaceOptionCard(
                info = defaultWorkspace,
                selected = activeWorkspace.uri == defaultWorkspace.uri,
                onClick = onSelectDefault,
            )

            // 最近文件夹（与文件浏览器 RecentAccessRepository 共享）
            if (dedupedRecents.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ai_workspace_section_recent),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dedupedRecents.forEach { entity ->
                        val info = remember(entity.uri, activeWorkspace.uri, activeWorkspace.hasWriteAccess) {
                            inspectUri(entity.uri)
                        }
                        WorkspaceOptionCard(
                            info = info,
                            selected = activeWorkspace.uri == entity.uri,
                            onClick = { onSelectRecent(entity, info) },
                        )
                    }
                }
            }

            // 底部右对齐操作区
            Spacer(modifier = Modifier.size(4.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OneSecondaryButton(
                    text = stringResource(R.string.ai_workspace_open_file_browser),
                    onClick = onOpenFileBrowser,
                )
                OnePrimaryButton(
                    text = stringResource(R.string.ai_workspace_pick_and_authorize),
                    onClick = onPickNewFolder,
                )
            }
        }
    }
}

@Composable
private fun WorkspaceOptionCard(
    info: ActiveWorkspaceInfo,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeColor = when {
        info.needsPermission -> MaterialTheme.colorScheme.error
        !info.hasWriteAccess -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val badgeText = when {
        info.needsPermission -> stringResource(R.string.ai_workspace_status_needs_permission)
        !info.hasWriteAccess -> stringResource(R.string.ai_workspace_status_read_only)
        else -> stringResource(R.string.ai_workspace_status_writable)
    }
    val leadingIcon = when {
        info.needsPermission -> Icons.Outlined.LineLock
        info.isDefault -> Icons.Outlined.LineFolder
        else -> Icons.Outlined.LineFolderCustom
    }

    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        style = if (selected) GlassStyle.Medium else GlassStyle.Regular,
        shape = ThemeCorners(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = info.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = info.displayPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) contentColor else badgeColor,
                    maxLines = 1,
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Outlined.LineCheckCircleOutline,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
