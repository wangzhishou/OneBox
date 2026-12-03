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

package com.wanbaohe.file.browser.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.ArrowUpward
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.OpenInNew
import com.t8rin.imagetoolbox.core.resources.icons.SelectAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDownward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFeatures
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileTransfer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolderCustom
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSchedule
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.wanbaohe.base.ui.ConfirmContentDialog
import com.wanbaohe.base.ui.card.AllFilesAccessPermissionCard
import com.wanbaohe.core.ui.utils.content.FileAccessResolver
import com.wanbaohe.core.ui.utils.content_pickers.rememberFolderPicker
import com.wanbaohe.core.ui.utils.helper.ContextUtils.hasAllFilesAccess
import com.wanbaohe.core.ui.utils.helper.ContextUtils.isAllFilesAccessDeclared
import com.wanbaohe.core.ui.utils.helper.ContextUtils.takePersistablePermission
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.editor.EditorToolLabel
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassDense
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBarStyle
import com.wanbaohe.file.browser.R
import com.wanbaohe.file.browser.model.FileBrowserState
import com.wanbaohe.file.browser.model.FileBrowserViewMode
import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.model.SortConfig
import com.wanbaohe.file.browser.model.SortOrder
import com.wanbaohe.file.browser.model.SortType
import com.wanbaohe.file.browser.screenLogic.FileBrowserComponent
import com.wanbaohe.file.browser.ui.BatchRenameDialog
import com.wanbaohe.file.browser.ui.EmptyFolderState
import com.wanbaohe.file.browser.ui.ErrorState
import com.wanbaohe.file.browser.ui.FileDetailsDialog
import com.wanbaohe.file.browser.ui.FileList
import com.wanbaohe.file.browser.ui.LoadingState
import com.wanbaohe.file.browser.ui.NoPermissionState
import com.wanbaohe.file.browser.ui.RecentAccessList
import com.wanbaohe.file.browser.ui.SearchEmptyState
import com.wanbaohe.file.browser.utils.MediaExtensionUtils
import kotlinx.coroutines.launch
import java.io.File
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCreateNewFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare

/**
 * File browser main screen
 */
@Composable
fun FileBrowserScreen(
    fileBrowserComponent: FileBrowserComponent,
    onGoBack: () -> Unit
) {
    val state by fileBrowserComponent.state.collectAsState()
    val sortConfig by fileBrowserComponent.sortConfig.collectAsState()
    val showHiddenFiles by fileBrowserComponent.showHiddenFiles.collectAsState()
    val breadcrumbs by fileBrowserComponent.breadcrumbs.collectAsState()
    val isPortrait by isPortraitOrientationAsState()
    val navDestination by fileBrowserComponent.navDestination.collectAsState()
    val currentUri by fileBrowserComponent.currentUri.collectAsState()
    val viewMode by fileBrowserComponent.viewMode.collectAsState()
    val selectionMode by fileBrowserComponent.selectionMode.collectAsState()
    val selectedUris by fileBrowserComponent.selectedUris.collectAsState()
    val clipboard by fileBrowserComponent.clipboard.collectAsState()
    val lastUndoBatchId by fileBrowserComponent.lastUndoBatchId.collectAsState()
    val lastUndoCount by fileBrowserComponent.lastUndoCount.collectAsState()

    val context = LocalContext.current
    val isSearchMode = remember { mutableStateOf(false) }
    val searchQuery = remember { mutableStateOf("") }

    val folderPicker = rememberFolderPicker(
        onSuccess = { treeUri ->
            treeUri.takePersistablePermission()
            fileBrowserComponent.openTree(treeUri)
        }
    )
    val coroutineScope = rememberCoroutineScope()

    val openItem: (FileItem) -> Unit = { item ->
        if (item.isAccessible) {
            fileBrowserComponent.onItemClick(item)
        } else {
            folderPicker.pickFolder(initialFolderUri(context, currentUri))
        }
    }

    val storageListingRestricted = remember(context, currentUri) {
        currentUri != null &&
            !context.isAllFilesAccessDeclared() &&
            !context.hasAllFilesAccess() &&
            currentUri?.scheme == "file" &&
            !isAppOwnedPath(context, currentUri)
    }

    val showDeleteDialog = remember { mutableStateOf(false) }
    val showClearRecentsDialog = remember { mutableStateOf(false) }
    val showRenameDialog = remember { mutableStateOf(false) }
    val showNewFolderDialog = remember { mutableStateOf(false) }
    val newFolderInput = remember { mutableStateOf("") }
    val renameInput = remember { mutableStateOf("") }
    val batchRenameTargets = remember { mutableStateOf<List<FileItem>?>(null) }
    val detailsTarget = remember { mutableStateOf<FileItem?>(null) }
    val errorMessage = remember { mutableStateOf<String?>(null) }

    val selectedItems = remember(state, selectedUris) {
        (state as? FileBrowserState.Success)
            ?.files
            ?.filter { it.uri in selectedUris }
            .orEmpty()
    }

    val selectedTotalBytes = remember(selectedItems) {
        selectedItems.filter { !it.isDirectory && it.size > 0L }.sumOf { it.size }
    }

    LaunchedEffect(selectedItems) {
        renameInput.value = selectedItems.singleOrNull()?.name.orEmpty()
    }

    val deleteNamesText = remember(selectedItems) { selectedItems.map { it.name } }
    val directoryKey = remember(currentUri, navDestination) {
        "${navDestination.name}:${currentUri?.toString() ?: "root"}"
    }

    val renderSelectionBar: @Composable () -> Unit = {
        val singleSelected = selectedItems.singleOrNull()
        val canOpenWith = singleSelected != null && !singleSelected.isDirectory
        val canShare = selectedItems.any { !it.isDirectory }
        SelectionActionBar(
            selectedCount = selectedUris.size,
            canOpenWith = canOpenWith,
            canShare = canShare,
            canShowDetails = singleSelected != null,
            onClearSelection = fileBrowserComponent::exitSelectionMode,
            onInvertSelection = fileBrowserComponent::invertSelection,
            onOpenWith = fileBrowserComponent::openSelectedWithSystemChooser,
            onShare = { shareSelectedFiles(context, selectedItems) },
            onCopy = {
                val count = selectedUris.size
                fileBrowserComponent.copySelectedToClipboard()
                ActionUtils.showToast(context.getString(R.string.clipboard_copy_status, count))
            },
            onMove = {
                val count = selectedUris.size
                fileBrowserComponent.cutSelectedToClipboard()
                ActionUtils.showToast(context.getString(R.string.clipboard_move_status, count))
            },
            onRename = {
                if (selectedItems.size == 1) {
                    showRenameDialog.value = true
                } else if (selectedItems.size > 1) {
                    batchRenameTargets.value = selectedItems
                }
            },
            onDetails = { detailsTarget.value = singleSelected },
            onDelete = { showDeleteDialog.value = true },
        )
    }

    BaseScreen(
        title = {
            if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
                val titleText = if (selectedTotalBytes > 0L) {
                    stringResource(
                        R.string.selected_count_with_size,
                        selectedUris.size,
                        MediaExtensionUtils.formatBytes(selectedTotalBytes)
                    )
                } else {
                    stringResource(R.string.selected_count, selectedUris.size)
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            } else {
                Text(
                    text = stringResource(R.string.file_browser_title),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            }
        },
        navigationIcon = {
            IconButton(
                onClick = {
                    if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
                        fileBrowserComponent.exitSelectionMode()
                    } else {
                        onGoBack()
                    }
                }
            ) {
                Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(
                        if (selectionMode != FileBrowserComponent.SelectionMode.NONE) R.string.cd_exit_selection
                        else R.string.cd_back_button
                    )
                )
            }
        },
        actions = {
            if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
                IconButton(onClick = fileBrowserComponent::selectAll) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.SelectAll,
                        contentDescription = stringResource(R.string.cd_select_all)
                    )
                }
                IconButton(onClick = fileBrowserComponent::exitSelectionMode) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.cd_exit_selection)
                    )
                }
                return@BaseScreen null
            }

            if (navDestination == FileBrowserComponent.NavDestination.RECENTS) {
                IconButton(onClick = { showClearRecentsDialog.value = true }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.cd_clear_recents),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = {
                    if (isSearchMode.value) {
                        isSearchMode.value = false
                        searchQuery.value = ""
                    } else {
                        isSearchMode.value = true
                    }
                }
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                    contentDescription = stringResource(
                        if (isSearchMode.value) R.string.cd_close_search else R.string.cd_open_search
                    )
                )
            }

            var showMoreMenu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                        contentDescription = stringResource(com.shifenmiao.core.R.string.open_menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    if (navDestination != FileBrowserComponent.NavDestination.RECENTS) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_new_folder)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCreateNewFolder,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                newFolderInput.value = ""
                                showNewFolderDialog.value = true
                            }
                        )
                        val currentFiles = (state as? FileBrowserState.Success)?.files.orEmpty()
                        if (currentFiles.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_batch_rename)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.DriveFileRenameOutline,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    batchRenameTargets.value = currentFiles
                                }
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open_folder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolderCustom,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            folderPicker.pickFolder()
                        }
                    )
                }
            }
        },
        onGoBack = {
            if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
                fileBrowserComponent.exitSelectionMode()
            } else {
                onGoBack()
            }
        },
        isBackHandler = false,
        showNavigationBarsPadding = false
    ) {
        if (selectionMode == FileBrowserComponent.SelectionMode.NONE &&
            navDestination != FileBrowserComponent.NavDestination.RECENTS
        ) {
            NavigationToolbar(
                breadcrumbs = breadcrumbs,
                onBreadcrumbClick = fileBrowserComponent::navigateToUri,
                canNavigateUp = currentUri != null,
                onNavigateUp = fileBrowserComponent::navigateUp,
                viewMode = viewMode,
                onToggleViewMode = fileBrowserComponent::toggleViewMode,
                sortConfig = sortConfig,
                onSortTypeChange = fileBrowserComponent::changeSortType,
                showHiddenFiles = showHiddenFiles,
                onToggleShowHiddenFiles = fileBrowserComponent::toggleShowHiddenFiles,
            )
            AllFilesAccessPermissionCard(
                modifier = Modifier.padding(
                    horizontal = AppTheme.dimens.paddingNormal,
                    vertical = AppTheme.dimens.spaceSmall
                )
            )
        }

        AnimatedVisibility(
            visible = isSearchMode.value,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            GlassOutlinedTextField(
                value = searchQuery.value,
                onValueChange = { value -> searchQuery.value = value },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.file_browser_search_hint)) },
                keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Search),
                trailingIcon = {
                    if (searchQuery.value.isNotEmpty()) {
                        IconButton(onClick = { searchQuery.value = "" }) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.paddingNormal)
            )
        }

        val activeBanners: @Composable () -> Unit = {
            val activeClip = clipboard
            if (activeClip != null &&
                selectionMode == FileBrowserComponent.SelectionMode.NONE &&
                navDestination != FileBrowserComponent.NavDestination.RECENTS
            ) {
                ClipboardPasteBar(
                    clipboard = activeClip,
                    onPaste = {
                        coroutineScope.launch {
                            fileBrowserComponent.pasteClipboardToCurrentDir().fold(
                                onSuccess = { count ->
                                    ActionUtils.showToast(context.getString(R.string.paste_success, count))
                                },
                                onFailure = { errorMessage.value = it.message }
                            )
                        }
                    },
                    onCancel = fileBrowserComponent::clearClipboard,
                )
            }
            if (lastUndoBatchId != null && lastUndoCount > 0) {
                BatchRenameUndoBar(
                    renamedCount = lastUndoCount,
                    onUndo = {
                        coroutineScope.launch {
                            val res = fileBrowserComponent.undoLastBatchRename()
                            if (res.failedCount == 0) {
                                ActionUtils.showToast(
                                    context.getString(R.string.batch_rename_undone, res.renamedCount)
                                )
                            } else {
                                errorMessage.value = res.errors.firstOrNull()
                            }
                        }
                    },
                    onDismiss = fileBrowserComponent::dismissUndoBanner,
                )
            }
        }

        if (isPortrait) {
            FileBrowserContent(
                state = state,
                onItemClick = openItem,
                onItemLongClick = fileBrowserComponent::onItemLongClick,
                onRetry = fileBrowserComponent::refresh,
                isPortrait = true,
                onRecentClick = fileBrowserComponent::openRecent,
                viewMode = viewMode,
                searchQuery = if (isSearchMode.value) searchQuery.value else "",
                storageListingRestricted = storageListingRestricted,
                onPickFolder = { folderPicker.pickFolder(initialFolderUri(context, currentUri)) },
                directoryKey = directoryKey,
                initialScrollPosition = fileBrowserComponent.getScrollPosition(directoryKey),
                onSaveScrollPosition = fileBrowserComponent::saveScrollPosition,
            )

            activeBanners()

            if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
                renderSelectionBar()
            } else {
                FileBrowserBottomBar(
                    current = navDestination,
                    onHome = fileBrowserComponent::openHome,
                    onRecents = fileBrowserComponent::openRecents,
                    onWorkspace = fileBrowserComponent::openWorkspace
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                FileBrowserRail(
                    current = navDestination,
                    onHome = fileBrowserComponent::openHome,
                    onRecents = fileBrowserComponent::openRecents,
                    onWorkspace = fileBrowserComponent::openWorkspace
                )
                Column(modifier = Modifier.fillMaxSize()) {
                    FileBrowserContent(
                        state = state,
                        onItemClick = openItem,
                        onItemLongClick = fileBrowserComponent::onItemLongClick,
                        onRetry = fileBrowserComponent::refresh,
                        isPortrait = false,
                        onRecentClick = fileBrowserComponent::openRecent,
                        viewMode = viewMode,
                        searchQuery = if (isSearchMode.value) searchQuery.value else "",
                        storageListingRestricted = storageListingRestricted,
                        onPickFolder = { folderPicker.pickFolder(initialFolderUri(context, currentUri)) },
                        directoryKey = directoryKey,
                        initialScrollPosition = fileBrowserComponent.getScrollPosition(directoryKey),
                        onSaveScrollPosition = fileBrowserComponent::saveScrollPosition,
                    )

                    activeBanners()

                    if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
                        renderSelectionBar()
                    }
                }
            }
        }
    }

    if (showDeleteDialog.value) {
        val expanded = remember { mutableStateOf(false) }
        val previewNames = deleteNamesText.take(8)
        val showExpandToggle = deleteNamesText.size > previewNames.size

        ConfirmContentDialog(
            title = stringResource(com.shifenmiao.core.R.string.ai_chat_delete_title),
            confirmButtonText = stringResource(com.shifenmiao.core.R.string.button_confirm),
            dismissButtonText = stringResource(com.shifenmiao.core.R.string.button_cancel),
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = null
                )
            },
            onConfirm = {
                coroutineScope.launch {
                    fileBrowserComponent.deleteSelected().onFailure {
                        errorMessage.value = it.message
                    }
                }
                showDeleteDialog.value = false
            },
            onDismiss = { showDeleteDialog.value = false },
            showDialog = showDeleteDialog.value
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(R.string.dialog_delete_message, selectedUris.size),
                    textAlign = TextAlign.Start
                )

                if (deleteNamesText.isNotEmpty()) {
                    val namesToShow = if (expanded.value) deleteNamesText else previewNames
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (expanded.value) {
                                    Modifier
                                        .defaultMinSize(minHeight = 64.dp)
                                        .heightIn(max = 240.dp)
                                } else {
                                    Modifier.wrapContentHeight()
                                }
                            )
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(namesToShow) { name ->
                                Text(
                                    text = "• $name",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!expanded.value && showExpandToggle) {
                                item {
                                    Text(
                                        text = "• …",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (showExpandToggle) {
                        TextButton(onClick = { expanded.value = !expanded.value }) {
                            Icon(
                                imageVector = if (expanded.value) {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandLess
                                } else {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore
                                },
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (expanded.value) R.string.collapse else R.string.expand
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog.value) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showRenameDialog.value = false },
            title = { Text(stringResource(R.string.dialog_rename_title)) },
            text = {
                GlassOutlinedTextField(
                    value = renameInput.value,
                    onValueChange = { renameInput.value = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.dialog_rename_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameInput.value.isNotBlank(),
                    onClick = {
                        showRenameDialog.value = false
                        coroutineScope.launch {
                            fileBrowserComponent.renameSingleSelected(renameInput.value)
                                .onFailure { errorMessage.value = it.message }
                        }
                    }
                ) {
                    Text(stringResource(R.string.dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog.value = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    if (showNewFolderDialog.value) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showNewFolderDialog.value = false },
            title = { Text(stringResource(R.string.dialog_new_folder_title)) },
            text = {
                GlassOutlinedTextField(
                    value = newFolderInput.value,
                    onValueChange = { newFolderInput.value = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.dialog_new_folder_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newFolderInput.value.isNotBlank(),
                    onClick = {
                        showNewFolderDialog.value = false
                        coroutineScope.launch {
                            fileBrowserComponent.createFolder(newFolderInput.value)
                                .onFailure { errorMessage.value = it.message }
                        }
                    }
                ) {
                    Text(stringResource(R.string.dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog.value = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    val activeBatchTargets = batchRenameTargets.value
    if (activeBatchTargets != null) {
        BatchRenameDialog(
            targetItems = activeBatchTargets,
            buildPlan = { rule, excluded ->
                fileBrowserComponent.buildBatchRenamePlan(activeBatchTargets, rule, excluded)
            },
            onConfirm = { plan ->
                batchRenameTargets.value = null
                coroutineScope.launch {
                    val result = fileBrowserComponent.executeBatchRename(plan, activeBatchTargets)
                    if (result.failedCount > 0) {
                        errorMessage.value = result.errors.firstOrNull()
                    }
                }
            },
            onDismiss = { batchRenameTargets.value = null }
        )
    }

    val activeDetails = detailsTarget.value
    if (activeDetails != null) {
        FileDetailsDialog(
            item = activeDetails,
            loadCreatedAt = { fileBrowserComponent.getCreatedAt(activeDetails.uri) },
            onDismiss = { detailsTarget.value = null }
        )
    }

    if (showClearRecentsDialog.value) {
        EnhancedAlertDialog(
            visible = true,
            containerColor = AppTheme.colors.getContainerSurfaceColor(),
            onDismissRequest = { showClearRecentsDialog.value = false },
            title = { Text(stringResource(R.string.dialog_clear_recents_title)) },
            text = { Text(stringResource(R.string.dialog_clear_recents_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearRecentsDialog.value = false
                        fileBrowserComponent.clearRecents()
                    }
                ) {
                    Text(stringResource(R.string.dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearRecentsDialog.value = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }

    if (errorMessage.value != null) {
        EnhancedAlertDialog(
            visible = true,
            containerColor = AppTheme.colors.getContainerSurfaceColor(),
            onDismissRequest = { errorMessage.value = null },
            title = { Text(stringResource(R.string.error_loading_title)) },
            text = { Text(stringResource(R.string.operation_failed, errorMessage.value ?: "")) },
            confirmButton = {
                TextButton(onClick = { errorMessage.value = null }) {
                    Text(stringResource(R.string.dialog_confirm))
                }
            }
        )
    }

    BackHandler {
        if (selectionMode != FileBrowserComponent.SelectionMode.NONE) {
            fileBrowserComponent.exitSelectionMode()
            return@BackHandler
        }
        if (currentUri != null) {
            fileBrowserComponent.navigateUp()
            return@BackHandler
        }
        onGoBack()
    }
}

private fun shareSelectedFiles(context: Context, items: List<FileItem>) {
    val files = items.filter { !it.isDirectory }
    if (files.isEmpty()) return
    val authority = "${context.packageName}.fileprovider"
    val uris = ArrayList<Uri>(files.size)
    for (item in files) {
        val shareUri = if (item.uri.scheme == "file") {
            val path = item.uri.path ?: continue
            runCatching { FileProvider.getUriForFile(context, authority, File(path)) }.getOrNull()
        } else {
            item.uri
        }
        if (shareUri != null) uris += shareUri
    }
    if (uris.isEmpty()) return

    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = files.first().mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share)))
    }
}

@Composable
private fun ClipboardPasteBar(
    clipboard: FileBrowserComponent.ClipboardState,
    onPaste: () -> Unit,
    onCancel: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.paddingNormal, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    if (clipboard.action == FileBrowserComponent.ClipboardAction.COPY) {
                        R.string.clipboard_copy_status
                    } else {
                        R.string.clipboard_move_status
                    },
                    clipboard.uris.size
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.dialog_cancel))
            }
            TextButton(onClick = onPaste) {
                Text(stringResource(R.string.action_paste))
            }
        }
    }
}

@Composable
private fun BatchRenameUndoBar(
    renamedCount: Int,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.paddingNormal, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.batch_rename_done_undo, renamedCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onUndo) {
                Text(stringResource(R.string.batch_rename_undo))
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.dialog_cancel),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun shortenBreadcrumbs(
    breadcrumbs: List<Pair<String, Uri?>>
): List<Pair<String, Uri?>> {
    if (breadcrumbs.size <= MAX_BREADCRUMB_SEGMENTS) {
        return breadcrumbs.map { (name, uri) -> name.truncateSegment() to uri }
    }
    val tail = breadcrumbs.takeLast(MAX_BREADCRUMB_SEGMENTS - 1)
    val hiddenParent = breadcrumbs[breadcrumbs.size - tail.size - 1]
    return listOf("…" to hiddenParent.second) +
        tail.map { (name, uri) -> name.truncateSegment() to uri }
}

private fun String.truncateSegment(maxLength: Int = 18): String =
    if (length <= maxLength) this else take(maxLength - 1) + "…"

private const val MAX_BREADCRUMB_SEGMENTS = 3

@Composable
private fun NavigationToolbar(
    breadcrumbs: List<Pair<String, Uri?>>,
    onBreadcrumbClick: (Uri?) -> Unit,
    canNavigateUp: Boolean,
    onNavigateUp: () -> Unit,
    viewMode: FileBrowserViewMode,
    onToggleViewMode: () -> Unit,
    sortConfig: SortConfig,
    onSortTypeChange: (SortType) -> Unit,
    showHiddenFiles: Boolean,
    onToggleShowHiddenFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val iconSize = 16.dp
    val visibleBreadcrumbs = remember(breadcrumbs) { shortenBreadcrumbs(breadcrumbs) }

    LaunchedEffect(visibleBreadcrumbs) {
        withFrameNanos { }
        scrollState.scrollTo(scrollState.maxValue)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 7.dp, end = 12.dp, top = 0.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (canNavigateUp) {
            IconButton(onClick = onNavigateUp) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ArrowUpward,
                    contentDescription = stringResource(R.string.cd_navigate_up),
                    modifier = Modifier.size(iconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            IconButton(onClick = { }, enabled = false) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp,
                    contentDescription = stringResource(R.string.cd_navigate_up),
                    modifier = Modifier.size(iconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleBreadcrumbs.forEachIndexed { index, (name, uri) ->
                val isLast = index == visibleBreadcrumbs.size - 1
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    color = if (isLast) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier
                        .clickable(enabled = !isLast) { onBreadcrumbClick(uri) }
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                )
                if (!isLast) {
                    Text(
                        text = "/",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }

        IconButton(onClick = onToggleViewMode) {
            Icon(
                imageVector = if (viewMode == FileBrowserViewMode.LIST) {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFeatures
                } else {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewList
                },
                contentDescription = stringResource(
                    if (viewMode == FileBrowserViewMode.LIST) R.string.cd_switch_to_grid
                    else R.string.cd_switch_to_list
                ),
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box {
            TextButton(onClick = { sortMenuExpanded = true }) {
                Icon(
                    imageVector = if (sortConfig.order == SortOrder.ASCENDING) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ArrowUpward
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowDownward
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when (sortConfig.type) {
                        SortType.NAME -> stringResource(R.string.sort_name)
                        SortType.DATE -> stringResource(R.string.sort_date)
                        SortType.SIZE -> stringResource(R.string.sort_size)
                        SortType.TYPE -> stringResource(R.string.sort_type)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            EnhancedDropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false }
            ) {
                SortType.entries.forEach { sortType ->
                    val isSelected = sortConfig.type == sortType
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = when (sortType) {
                                    SortType.NAME -> stringResource(R.string.sort_name)
                                    SortType.DATE -> stringResource(R.string.sort_date)
                                    SortType.SIZE -> stringResource(R.string.sort_size)
                                    SortType.TYPE -> stringResource(R.string.sort_type)
                                },
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        },
                        onClick = {
                            onSortTypeChange(sortType)
                            sortMenuExpanded = false
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = if (sortConfig.order == SortOrder.ASCENDING) {
                                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ArrowUpward
                                    } else {
                                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArrowDownward
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_show_hidden)) },
                    onClick = {
                        onToggleShowHiddenFiles()
                        sortMenuExpanded = false
                    },
                    trailingIcon = if (showHiddenFiles) {
                        {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null
                )
            }
        }
    }
}

private fun isAppOwnedPath(context: Context, uri: Uri?): Boolean {
    val path = uri?.takeIf { it.scheme == "file" }?.path ?: return false
    val own = buildList {
        context.getExternalFilesDir(null)?.path?.let(::add)
        context.filesDir?.path?.let(::add)
        context.noBackupFilesDir?.path?.let(::add)
        context.cacheDir?.path?.let(::add)
        context.codeCacheDir?.path?.let(::add)
        context.externalCacheDirs?.forEach { dir -> dir?.path?.let(::add) }
    }
    return own.any { root -> path == root || path.startsWith("$root/") }
}

private fun initialFolderUri(context: Context, uri: Uri?): Uri? {
    return when {
        uri == null -> null
        uri.scheme == "file" -> FileAccessResolver(context).initialFolderTreeUri("$uri/.")
        DocumentsContract.isTreeUri(uri) -> runCatching {
            DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
        }.getOrNull()
        else -> uri
    }
}

@Composable
private fun RestrictedStorageHint(onPickFolder: () -> Unit) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.paddingNormal, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.file_browser_restricted_files_hint),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onPickFolder) {
                Text(text = stringResource(R.string.open_folder))
            }
        }
    }
}

@Composable
private fun ColumnScope.FileBrowserContent(
    state: FileBrowserState,
    onItemClick: (FileItem) -> Unit,
    onItemLongClick: ((FileItem) -> Unit)? = null,
    onRetry: () -> Unit,
    isPortrait: Boolean,
    onRecentClick: ((Uri) -> Unit)? = null,
    viewMode: FileBrowserViewMode = FileBrowserViewMode.LIST,
    searchQuery: String = "",
    storageListingRestricted: Boolean = false,
    onPickFolder: (() -> Unit)? = null,
    directoryKey: String = "",
    initialScrollPosition: Pair<Int, Int>? = null,
    onSaveScrollPosition: ((String, Int, Int) -> Unit)? = null,
) {
    val horizontalPadding = if (isPortrait) 16.dp else 8.dp
    val contentPadding = PaddingValues(
        start = horizontalPadding,
        end = horizontalPadding,
        top = 0.dp,
        bottom = 8.dp
    )

    when (state) {
        is FileBrowserState.Idle, is FileBrowserState.Loading -> LoadingState()

        is FileBrowserState.Success -> {
            val filteredFiles = remember(state.files, searchQuery) {
                if (searchQuery.isBlank()) {
                    state.files
                } else {
                    val q = searchQuery.trim()
                    state.files.filter { it.name.contains(q, ignoreCase = true) }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                val hiddenDocuments = remember(storageListingRestricted, state.files) {
                    storageListingRestricted && state.files.any { !it.isDirectory }
                }
                val hasInaccessible = remember(state.files) {
                    state.files.any { !it.isAccessible }
                }
                if ((hiddenDocuments || hasInaccessible) && onPickFolder != null) {
                    RestrictedStorageHint(onPickFolder = onPickFolder)
                }
                if (filteredFiles.isEmpty() && searchQuery.isNotBlank()) {
                    SearchEmptyState(modifier = Modifier.fillMaxSize())
                } else {
                    FileList(
                        files = filteredFiles,
                        onItemClick = onItemClick,
                        onItemLongClick = onItemLongClick,
                        contentPadding = contentPadding,
                        viewMode = viewMode,
                        directoryKey = directoryKey,
                        initialScrollPosition = initialScrollPosition,
                        onSaveScrollPosition = onSaveScrollPosition,
                    )
                }
            }
        }

        is FileBrowserState.Empty -> {
            EmptyFolderState(
                modifier = Modifier.weight(1f),
                showStorageHint = storageListingRestricted,
                onPickFolder = onPickFolder
            )
        }

        is FileBrowserState.Error -> {
            ErrorState(
                message = state.message,
                onRetry = onRetry,
                modifier = Modifier.weight(1f)
            )
        }

        is FileBrowserState.NoPermission -> {
            NoPermissionState(modifier = Modifier.weight(1f))
        }

        is FileBrowserState.Recents -> {
            RecentAccessList(
                items = state.items,
                onItemClick = { uri -> onRecentClick?.invoke(uri) },
                viewMode = viewMode,
                contentPadding = contentPadding,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
        }

        is FileBrowserState.RecentsEmpty -> {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.nav_recents),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.recents_empty_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FileBrowserBottomBar(
    current: FileBrowserComponent.NavDestination,
    onHome: () -> Unit,
    onRecents: () -> Unit,
    onWorkspace: () -> Unit
) {
    val items = listOf(
        BottomNavItem(
            id = FileBrowserComponent.NavDestination.HOME.name,
            label = stringResource(R.string.nav_home),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp,
            contentDescription = stringResource(R.string.cd_nav_home),
        ),
        BottomNavItem(
            id = FileBrowserComponent.NavDestination.RECENTS.name,
            label = stringResource(R.string.nav_recents),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
            contentDescription = stringResource(R.string.cd_nav_recents),
        ),
        BottomNavItem(
            id = FileBrowserComponent.NavDestination.WORKSPACE.name,
            label = stringResource(R.string.nav_workspace),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder,
            contentDescription = stringResource(R.string.cd_nav_workspace),
        )
    )

    BottomNavigationBar(
        items = items,
        selectedItemId = current.name,
        onItemClick = { clicked ->
            when (clicked.id) {
                FileBrowserComponent.NavDestination.HOME.name -> onHome()
                FileBrowserComponent.NavDestination.RECENTS.name -> onRecents()
                FileBrowserComponent.NavDestination.WORKSPACE.name -> onWorkspace()
            }
        },
        tabTextStyle = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
        style = BottomNavigationBarStyle(tabHorizontalPadding = 4.dp)
    )
}

@Composable
private fun FileBrowserRail(
    current: FileBrowserComponent.NavDestination,
    onHome: () -> Unit,
    onRecents: () -> Unit,
    onWorkspace: () -> Unit
) {
    NavigationRail(
        containerColor = Color.Transparent,
        modifier = Modifier.glassBackground(
            GlassStyle.Medium,
            MaterialTheme.shapes.extraSmall,
            borderWidth = 0.dp
        )
    ) {
        NavigationRailItem(
            selected = current == FileBrowserComponent.NavDestination.HOME,
            onClick = onHome,
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp,
                    contentDescription = stringResource(R.string.cd_nav_home)
                )
            },
            label = { Text(stringResource(R.string.nav_home)) }
        )
        NavigationRailItem(
            selected = current == FileBrowserComponent.NavDestination.RECENTS,
            onClick = onRecents,
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.cd_nav_recents)
                )
            },
            label = { Text(stringResource(R.string.nav_recents)) }
        )
        NavigationRailItem(
            selected = current == FileBrowserComponent.NavDestination.WORKSPACE,
            onClick = onWorkspace,
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder,
                    contentDescription = stringResource(R.string.cd_nav_workspace)
                )
            },
            label = { Text(stringResource(R.string.nav_workspace)) }
        )
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    canOpenWith: Boolean,
    canShare: Boolean,
    canShowDetails: Boolean,
    onClearSelection: () -> Unit,
    onInvertSelection: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glassDense(shape = ThemeCorners(topStart = 24.dp, topEnd = 24.dp))
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            SelectionToolItem(
                label = stringResource(R.string.action_invert_selection),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.SelectAll,
                enabled = true,
                onClick = onInvertSelection
            )
            SelectionToolItem(
                label = stringResource(
                    if (selectedCount > 1) R.string.action_batch_rename else R.string.action_rename
                ),
                icon = if (selectedCount > 1) {
                    Icons.Outlined.DriveFileRenameOutline
                } else {
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit
                },
                enabled = selectedCount > 0,
                onClick = onRename
            )
            SelectionToolItem(
                label = stringResource(R.string.action_copy),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                enabled = selectedCount > 0,
                onClick = onCopy
            )
            SelectionToolItem(
                label = stringResource(R.string.action_move),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileTransfer,
                enabled = selectedCount > 0,
                onClick = onMove
            )
            SelectionToolItem(
                label = stringResource(R.string.action_share),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                enabled = canShare,
                onClick = onShare
            )
            SelectionToolItem(
                label = stringResource(R.string.open_with),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
                enabled = canOpenWith,
                onClick = onOpenWith
            )
            SelectionToolItem(
                label = stringResource(R.string.action_details),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo,
                enabled = canShowDetails,
                onClick = onDetails
            )
            SelectionToolItem(
                label = stringResource(R.string.action_delete),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                enabled = selectedCount > 0,
                destructive = true,
                onClick = onDelete
            )
            SelectionToolItem(
                label = stringResource(R.string.cd_clear_selection),
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSchedule,
                enabled = true,
                onClick = onClearSelection
            )
        }
    }
}

@Composable
private fun SelectionToolItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val contentColor = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .widthIn(min = 64.dp)
            .height(56.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(ShapeDefaults.default)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        EditorToolLabel(
            text = label,
            color = contentColor
        )
    }
}
