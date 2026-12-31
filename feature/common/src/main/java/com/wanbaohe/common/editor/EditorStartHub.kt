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

@file:Suppress("FunctionNaming")

package com.wanbaohe.common.editor

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.NoteAdd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDescription
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.system.OneBoxButtonIcon
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton

@Immutable
data class EditorRecentFileItem(
    val uri: String,
    val displayName: String,
    val pathHint: String?,
    val accessedAt: Long,
    val badge: String? = null,
)

@Immutable
data class EditorUnsavedDraftItem(
    val previewText: String,
)

private val HubCardShape: Shape = RoundedCornerShape(18.dp)
private val HubBadgeShape: Shape = RoundedCornerShape(10.dp)
private val HubHorizontalPadding: Dp = 16.dp
private val HubCardGap: Dp = 10.dp
private val HubCardHeight: Dp = 120.dp

/**
 * 编辑器通用启动工作台（Markdown 编辑器 / 代码编辑器共用）：
 * 统一 FlexBox 卡片网格：固定前置操作卡片（新建 / 打开 / 可选示例 / 可选继续草稿）+ 最近文件卡片。
 */
@Composable
fun EditorStartHub(
    fileIcon: ImageVector,
    recentFiles: List<EditorRecentFileItem>,
    unsavedDraft: EditorUnsavedDraftItem?,
    unreadableRecentItem: EditorRecentFileItem?,
    onNewBlank: () -> Unit,
    onOpenFile: () -> Unit,
    onOpenRecentFile: (EditorRecentFileItem) -> Unit,
    onRemoveRecentFile: (String) -> Unit,
    onClearRecentFiles: () -> Unit,
    onContinueDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onDismissUnreadableDialog: () -> Unit,
    modifier: Modifier = Modifier,
    sampleActionLabel: String? = null,
    onOpenSample: (() -> Unit)? = null,
) {
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        val contentWidth = (maxWidth - HubHorizontalPadding * 2).coerceAtLeast(240.dp)
        val columns = when {
            contentWidth >= 840.dp -> 4
            contentWidth >= 560.dp -> 3
            else -> 2
        }
        val cardWidth = ((contentWidth - HubCardGap * (columns - 1)) / columns).coerceAtLeast(112.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HubHorizontalPadding, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(HubCardGap)
                    rowGap(HubCardGap)
                },
            ) {
                HubActionCard(
                    icon = Icons.Outlined.NoteAdd,
                    label = stringResource(R.string.new_file),
                    onClick = onNewBlank,
                    cardWidth = cardWidth,
                    emphasized = true,
                )

                HubActionCard(
                    icon = Icons.Outlined.LineFileOpen,
                    label = stringResource(R.string.open_file),
                    onClick = onOpenFile,
                    cardWidth = cardWidth,
                    emphasized = false,
                )

                if (sampleActionLabel != null && onOpenSample != null) {
                    HubActionCard(
                        icon = Icons.Outlined.LineDescription,
                        label = sampleActionLabel,
                        onClick = onOpenSample,
                        cardWidth = cardWidth,
                        emphasized = false,
                    )
                }

                if (unsavedDraft != null) {
                    HubDraftCard(
                        draft = unsavedDraft,
                        cardWidth = cardWidth,
                        onContinue = onContinueDraft,
                        onDiscard = onDiscardDraft,
                    )
                }

                recentFiles.forEach { item ->
                    HubRecentFileCard(
                        item = item,
                        fileIcon = fileIcon,
                        cardWidth = cardWidth,
                        onClick = { onOpenRecentFile(item) },
                        onRemove = { onRemoveRecentFile(item.uri) },
                    )
                }
            }

            if (recentFiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = { showClearConfirmDialog = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.clear),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text(text = stringResource(R.string.file_viewer_clear_recent_title)) },
            text = {
                Text(
                    text = stringResource(R.string.file_viewer_clear_recent_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearRecentFiles()
                    },
                ) {
                    Text(text = stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    unreadableRecentItem?.let { item ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = onDismissUnreadableDialog,
            title = { Text(text = stringResource(R.string.file_viewer_recent_unreadable_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.file_viewer_recent_unreadable_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onRemoveRecentFile(item.uri) }) {
                    Text(text = stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissUnreadableDialog) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun HubActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    cardWidth: Dp,
    emphasized: Boolean,
) {
    val tint = MaterialTheme.colorScheme.primaryContainer
    val emphasizedContentColor = tintedGlassContentColor(tint)
    val badgeBg: Color
    val iconTint: Color
    val titleColor: Color

    if (emphasized) {
        badgeBg = emphasizedContentColor.copy(alpha = 0.14f)
        iconTint = emphasizedContentColor
        titleColor = emphasizedContentColor
    } else {
        badgeBg = MaterialTheme.colorScheme.surfaceContainerHigh
        iconTint = MaterialTheme.colorScheme.onPrimaryContainer
        titleColor = MaterialTheme.colorScheme.onSurface
    }

    GlassCard(
        onClick = onClick,
        modifier = Modifier
            .width(cardWidth)
            .height(HubCardHeight),
        shape = HubCardShape,
        colors = if (emphasized) tintedGlassCardColors(tint) else null,
        style = if (emphasized) GlassStyle.Medium else GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(HubBadgeShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HubDraftCard(
    draft: EditorUnsavedDraftItem,
    cardWidth: Dp,
    onContinue: () -> Unit,
    onDiscard: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.secondaryContainer
    val contentColor = tintedGlassContentColor(tint)

    GlassCard(
        onClick = onContinue,
        modifier = Modifier
            .width(cardWidth)
            .height(HubCardHeight),
        shape = HubCardShape,
        colors = tintedGlassCardColors(tint),
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, top = 12.dp, end = 8.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(HubBadgeShape)
                        .background(contentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDescription,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onDiscard,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.discard),
                        tint = contentColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.editor_continue_draft),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (draft.previewText.isNotBlank()) {
                    Text(
                        text = draft.previewText,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HubRecentFileCard(
    item: EditorRecentFileItem,
    fileIcon: ImageVector,
    cardWidth: Dp,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val relativeTime = remember(item.accessedAt) {
        DateUtils.getRelativeTimeSpanString(
            item.accessedAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()
    }

    GlassCard(
        onClick = onClick,
        modifier = Modifier
            .width(cardWidth)
            .height(HubCardHeight),
        shape = HubCardShape,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(HubBadgeShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!item.badge.isNullOrBlank()) {
                        Text(
                            text = item.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    } else {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val ExitDialogButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/**
 * 编辑器退出未保存确认弹窗（Markdown / 代码编辑器共用）：
 * 精简按钮文案（放弃 / 取消 / 保存），内容自适应宽度，由 EnhancedAlertDialog 内置 FlexBox 自适应单行排布。
 */
@Composable
fun EditorExitConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSaveAndExit: () -> Unit,
    onDiscard: () -> Unit,
) {
    EnhancedAlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.unsaved_changes)) },
        text = { Text(stringResource(R.string.unsaved_changes_message)) },
        dismissButton = {
            OneBoxPillButton(
                text = stringResource(R.string.discard),
                onClick = onDiscard,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                contentPadding = ExitDialogButtonPadding,
                leadingIcon = {
                    OneBoxButtonIcon(
                        imageVector = Icons.Outlined.LineClose,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
            )
            OneBoxPillButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                contentPadding = ExitDialogButtonPadding,
            )
        },
        confirmButton = {
            OneBoxPillButton(
                text = stringResource(R.string.code_editor_save),
                onClick = onSaveAndExit,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                contentPadding = ExitDialogButtonPadding,
                leadingIcon = {
                    OneBoxButtonIcon(
                        imageVector = Icons.Outlined.Check,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                },
            )
        },
    )
}
