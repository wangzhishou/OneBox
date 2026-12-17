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

package com.wanbaohe.markdown.edit.screen

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.editor.EditorMediaStore
import com.shifenmiao.common.editor.NativeMarkdownEditor
import com.shifenmiao.common.editor.rememberNativeMarkdownEditorState
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.t8rin.imagetoolbox.core.resources.icons.NoteAdd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSaveAs
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.base.ui.button.SecondaryButton
import com.wanbaohe.common.editor.EditorStartHub
import com.wanbaohe.core.ui.utils.content.FileAccessGuidance
import com.wanbaohe.core.ui.utils.content.rememberFileAccessController
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.markdown.edit.component.MarkdownEditorComponent
import com.wanbaohe.markdown.edit.component.MarkdownEditorUiState
import com.wanbaohe.markdown.edit.export.NativeMarkdownPdfExporter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 纯净的 Markdown 编辑器页面
 *
 * - 无参直达时展示 [EditorStartHub]（新建空白 / 打开文件 / 继续草稿 / 最近编辑）
 * - 进入文档后展示基于 Compose 的 Native 所见即所得 Markdown 编辑器
 */
@Composable
fun MarkdownEditorScreen(
    component: MarkdownEditorComponent
) {
    val context = LocalComponentActivity.current
    val scope = rememberCoroutineScope()

    val uiState by component.uiState.collectAsState()
    val editorState = rememberNativeMarkdownEditorState(uiState.content)

    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    val showClearHistoryDialog = remember { mutableStateOf(false) }
    var restoredDraftKey by remember { mutableStateOf<String?>(null) }

    // 文件保存器（用于新建文件或另存为）
    val fileSaver = rememberFileCreator(
        mimeType = MimeType.Markdown,
        onFailure = { pendingAction = null },
        onSuccess = { uri ->
            scope.launch {
                val content = editorState.exportMarkdown()
                component.saveToNewFile(
                    context = context,
                    uri = uri,
                    content = content,
                    onSuccess = {
                        component.parseSaveResult(it)
                        pendingAction?.invoke()
                        pendingAction = null
                    },
                    onFailure = { msg: String ->
                        pendingAction = null
                        AppToastHost.showToast(msg)
                    }
                )
            }
        }
    )

    // 文件选择器
    val filePicker = rememberFilePicker(
        mimeType = MimeType.Markdown,
        onSuccess = { uri: Uri ->
            component.loadFile(context, uri)
        }
    )

    // file:// 直开无读权限时走统一授权引导(md 是非媒体文件,仅 SAF 文件夹授权这条路)
    val accessController = rememberFileAccessController(
        uriString = uiState.loadFailedUri?.toString() ?: "",
        isLoadFailed = uiState.loadFailed,
        mediaReadPermission = null
    )

    // 权限恢复(SAF 授权/已持久化授权命中)后用解析出的可读 Uri 重新加载
    LaunchedEffect(accessController.recoveredUriString) {
        accessController.recoveredUriString?.let { recovered ->
            runCatching { Uri.parse(recovered) }.getOrNull()?.let { uri ->
                component.loadFile(context, uri)
            }
        }
    }

    // 仅在外部加载/切换文档（loadVersion 变化）时同步到 Native 编辑器，保存不再重置光标和滚动位置
    LaunchedEffect(uiState.loadVersion, uiState.isLoading, uiState.loadFailed, uiState.isLandingMode) {
        if (!uiState.isLandingMode && !uiState.isLoading && !uiState.loadFailed) {
            editorState.load(uiState.content)
            val draftKey = component.draftKey()
            if (restoredDraftKey != draftKey) {
                restoredDraftKey = draftKey
                component.restoreDraft()?.let { draft ->
                    editorState.load(draft)
                    component.markAsDirty()
                    AppToastHost.showToast(
                        context.getString(com.shifenmiao.common.R.string.native_editor_draft_restored)
                    )
                }
            }
        }
    }

    LaunchedEffect(editorState) {
        snapshotFlow { editorState.userContentVersion }
            .drop(1)
            .collectLatest {
                delay(DRAFT_SAVE_DEBOUNCE_MS)
                component.persistDraft(editorState.exportMarkdown())
            }
    }

    fun handleActionWithConfirm(action: () -> Unit) {
        if (!uiState.isLandingMode && uiState.isDirty) {
            pendingAction = action
            showExitConfirmDialog = true
        } else {
            action()
        }
    }

    fun handleBackNavigation() {
        if (component.shouldReturnToLandingOnBack()) {
            handleActionWithConfirm {
                restoredDraftKey = null
                component.returnToLanding()
            }
        } else {
            handleActionWithConfirm { component.onGoBack() }
        }
    }

    BaseScreen(
        modifier = Modifier,
        title = resolveTitle(uiState).ifBlank { stringResource(R.string.markdown_editor) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        onGoBack = ::handleBackNavigation,
        supportGlassEffect = true,
        actions = {
            if (!uiState.isLandingMode) {
                // 保存按钮：有未保存改动时以强调色提示，保存中禁用防连点
                GlassIconButton(
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    onClick = {
                        scope.launch {
                            val content = editorState.exportMarkdown()
                            if (component.isEditMode()) {
                                component.saveEditResult(content) {
                                    AppToastHost.showToast(context.getString(R.string.save_success))
                                    component.onGoBack()
                                }
                            } else if (component.hasExistingFile()) {
                                component.saveToExistingFile(
                                    context = context,
                                    content = content,
                                    onSuccess = {
                                        component.parseSaveResult(saveResult = it)
                                    },
                                    onFailure = { msg ->
                                        AppToastHost.showToast(msg)
                                    }
                                )
                            } else {
                                fileSaver.make(component.generateFileNameFromContent(content))
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSave,
                        contentDescription = stringResource(R.string.save_file),
                        tint = if (uiState.isDirty) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }

                // 更多菜单
                Box {
                    GlassIconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Outlined.LineMore,
                            contentDescription = stringResource(R.string.open_menu)
                        )
                    }

                    EnhancedDropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (!component.isEditMode()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.new_file)) },
                                onClick = {
                                    showMenu = false
                                    handleActionWithConfirm {
                                        component.discardDraft()
                                        component.discardDraft("markdown_new_file")
                                        component.newFile()
                                        restoredDraftKey = component.draftKey()
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.NoteAdd,
                                        contentDescription = null
                                    )
                                }
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.open_file)) },
                                onClick = {
                                    showMenu = false
                                    handleActionWithConfirm {
                                        filePicker.pickFile()
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LineFileOpen,
                                        contentDescription = null
                                    )
                                }
                            )

                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.save_as)) },
                                onClick = {
                                    showMenu = false
                                    scope.launch {
                                        val content = editorState.exportMarkdown()
                                        fileSaver.make(component.generateFileNameFromContent(content))
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LineSaveAs,
                                        contentDescription = null
                                    )
                                }
                            )
                        }

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.save_as_pdf)) },
                            onClick = {
                                showMenu = false
                                scope.launch {
                                    val content = editorState.exportMarkdown()
                                    val printableContent = EditorMediaStore.resolveForDisplay(
                                        context = context,
                                        markdown = content,
                                    )

                                    NativeMarkdownPdfExporter.export(
                                        activity = context,
                                        markdown = printableContent,
                                        fileName = component.generatePdfFileNameFromContent(content),
                                    ) { flag, msg ->
                                        if (flag) {
                                            AppToastHost.showToast(
                                                msg ?: context.getString(R.string.save_success)
                                            )
                                        } else {
                                            AppToastHost.showToast(
                                                msg ?: context.getString(R.string.save_failed)
                                            )
                                        }
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.LinePdf,
                                    contentDescription = null
                                )
                            }
                        )

                        if (uiState.historyList.isNotEmpty()) {
                            HorizontalDivider()

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.recent_files),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                },
                                onClick = { },
                                enabled = false
                            )

                            uiState.historyList.take(5).forEach { entry ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = entry.displayName,
                                            maxLines = 1
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        handleActionWithConfirm {
                                            component.openRecentFile(context, entry)
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.LineHistory,
                                            contentDescription = null
                                        )
                                    }
                                )
                            }

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.clear_history),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showClearHistoryDialog.value = true
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        isBackHandler = false,
        showNavigationBarsPadding = false
    ) {
        if (uiState.isLandingMode) {
            EditorStartHub(
                heroIcon = Icons.Outlined.LineMarkdownEdit,
                heroTitle = stringResource(R.string.markdown_editor),
                heroSubtitle = stringResource(R.string.markdown_editor_hub_subtitle),
                fileIcon = Icons.Outlined.LineMarkdownEdit,
                recentFiles = uiState.historyList,
                unsavedDraft = uiState.unsavedNewDraft,
                unreadableRecentItem = uiState.unreadableRecentItem,
                onNewBlank = {
                    component.startBlankDocument()
                    restoredDraftKey = component.draftKey()
                },
                onOpenFile = { filePicker.pickFile() },
                onOpenRecentFile = { item -> component.openRecentFile(context, item) },
                onRemoveRecentFile = component::removeRecentFile,
                onClearRecentFiles = component::clearHistory,
                onContinueDraft = {
                    component.continueUnsavedNewDraft()
                    restoredDraftKey = component.draftKey()
                },
                onDiscardDraft = component::discardUnsavedNewDraft,
                onDismissUnreadableDialog = component::dismissUnreadableRecentDialog,
                sampleActionLabel = stringResource(R.string.editor_open_sample),
                onOpenSample = {
                    restoredDraftKey = null
                    component.openSampleDocument()
                },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                NativeMarkdownEditor(
                    state = editorState,
                    modifier = Modifier.fillMaxSize(),
                    useVectorDockIcons = true,
                    onContentChanged = component::markAsDirty,
                )

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.12f))
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent().changes.forEach { it.consume() }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                // 授权引导覆盖层:面板是深色设计,浅色页面上垫深色容器;
                // 静默检查已持久化授权期间只转 loading,不闪引导面板
                if (accessController.isCheckingPersistedGrants || accessController.isGuidanceVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF121212))
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent().changes.forEach { it.consume() }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (accessController.isGuidanceVisible) {
                            FileAccessGuidance(accessController)
                        } else {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }

    // 清空历史确认
    ClearHistoryConfirmDialog(
        showDialog = showClearHistoryDialog,
        onConfirm = component::clearHistory,
    )

    // 退出确认弹窗
    EnhancedAlertDialog(
        visible = showExitConfirmDialog,
        onDismissRequest = {
            showExitConfirmDialog = false
            pendingAction = null
        },
        title = { Text(stringResource(R.string.unsaved_changes)) },
        text = { Text(stringResource(R.string.unsaved_changes_message)) },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.save_file),
                modifier = Modifier.fillMaxWidth(),
            ) {
                showExitConfirmDialog = false
                scope.launch {
                    val content = editorState.exportMarkdown()
                    if (component.isEditMode()) {
                        component.saveEditResult(content) {
                            pendingAction?.invoke()
                            pendingAction = null
                        }
                    } else if (component.hasExistingFile()) {
                        component.saveToExistingFile(
                            context = context,
                            content = content,
                            onSuccess = {
                                component.parseSaveResult(saveResult = it)
                                pendingAction?.invoke()
                                pendingAction = null
                            },
                            onFailure = { msg ->
                                pendingAction = null
                                AppToastHost.showToast(msg)
                            }
                        )
                    } else {
                        fileSaver.make(component.generateFileNameFromContent(content))
                    }
                }
            }
        },
        dismissButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CancelButton(
                    text = stringResource(R.string.discard),
                    modifier = Modifier.weight(1f),
                ) {
                    showExitConfirmDialog = false
                    component.discardDraft()
                    val action = pendingAction
                    pendingAction = null
                    if (action != null) action.invoke()
                    else component.onGoBack()
                }
                SecondaryButton(
                    text = stringResource(com.shifenmiao.common.R.string.note_keep_editing),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            imageVector = com.wanbaohe.icons.LineEditorIcons.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    },
                    onClick = {
                        showExitConfirmDialog = false
                        pendingAction = null
                    }
                )
            }
        }
    )

    BackHandler(onBack = ::handleBackNavigation)
}

/**
 * 解析标题:
 * - 启动工作台模式返回空（交由默认标题 Markdown 编辑器显示）
 * - 优先 editTitle (edit 模式)
 * - 然后 fileName (打开文件)
 */
private fun resolveTitle(uiState: MarkdownEditorUiState): String {
    if (uiState.isLandingMode) return ""
    return when {
        !uiState.editTitle.isNullOrBlank() -> uiState.editTitle
        !uiState.fileName.isNullOrBlank() -> uiState.fileName
        else -> ""
    }
}

private const val DRAFT_SAVE_DEBOUNCE_MS = 800L
