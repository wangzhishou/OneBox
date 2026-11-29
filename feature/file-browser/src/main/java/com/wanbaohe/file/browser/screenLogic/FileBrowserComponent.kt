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

package com.wanbaohe.file.browser.screenLogic

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.recent.RecentAccessRepository
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.settings.domain.model.SettingsState
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.content.ContentRouter
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.file.browser.model.FileBrowserConfig
import com.wanbaohe.file.browser.model.FileBrowserState
import com.wanbaohe.file.browser.model.FileBrowserViewMode
import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.model.SortConfig
import com.wanbaohe.file.browser.model.SortOrder
import com.wanbaohe.file.browser.model.SortType
import com.wanbaohe.file.browser.prefs.FileBrowserPrefs
import com.wanbaohe.file.browser.rename.BatchRenameEngine
import com.wanbaohe.file.browser.rename.BatchRenameExecutionResult
import com.wanbaohe.file.browser.rename.BatchRenameExecutor
import com.wanbaohe.file.browser.rename.BatchRenamePlan
import com.wanbaohe.file.browser.rename.BatchRenameRule
import com.wanbaohe.file.browser.rename.BatchRenameSource
import com.wanbaohe.file.browser.utils.FileHelper
import com.wanbaohe.file.browser.utils.FileSorter
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

/**
 * Component managing file browser business logic and state.
 */
class FileBrowserComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @ApplicationContext private val context: Context,
    @Assisted private val initialUri: Uri?,
    @Assisted val onNavigate: (Screen) -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val fileHelper: FileHelper,
    private val batchRenameExecutor: BatchRenameExecutor,
    private val settingsManager: SettingsManager,
    private val contentRouter: ContentRouter,
    private val recentAccessRepository: RecentAccessRepository,
) : BaseComponent(dispatchersHolder, componentContext) {

    enum class NavDestination { HOME, RECENTS, WORKSPACE }

    enum class SelectionMode { NONE, SINGLE, MULTI }

    enum class ClipboardAction { COPY, MOVE }

    data class ClipboardState(
        val action: ClipboardAction,
        val uris: List<Uri>,
    )

    private var _settingsState: SettingsState = SettingsState.Default
    private val settingsState get() = _settingsState

    private val prefs: FileBrowserPrefs by lazy { FileBrowserPrefs(context) }

    private val _state = MutableStateFlow<FileBrowserState>(FileBrowserState.Idle)
    val state: StateFlow<FileBrowserState> = _state.asStateFlow()

    private val _currentUri = MutableStateFlow<Uri?>(null)
    val currentUri: StateFlow<Uri?> = _currentUri.asStateFlow()

    private val _breadcrumbs = MutableStateFlow<List<Pair<String, Uri?>>>(
        listOf(context.getString(com.wanbaohe.file.browser.R.string.root_path) to null)
    )
    val breadcrumbs: StateFlow<List<Pair<String, Uri?>>> = _breadcrumbs.asStateFlow()

    private val _sortConfig = MutableStateFlow(prefs.loadSortConfig())
    val sortConfig: StateFlow<SortConfig> = _sortConfig.asStateFlow()

    private val _showHiddenFiles = MutableStateFlow(prefs.loadShowHiddenFiles())
    val showHiddenFiles: StateFlow<Boolean> = _showHiddenFiles.asStateFlow()

    private val _navDestination = MutableStateFlow(NavDestination.HOME)
    val navDestination: StateFlow<NavDestination> = _navDestination.asStateFlow()

    private val _viewMode = MutableStateFlow(prefs.loadViewMode())
    val viewMode: StateFlow<FileBrowserViewMode> = _viewMode.asStateFlow()

    private val _selectionMode = MutableStateFlow(SelectionMode.NONE)
    val selectionMode: StateFlow<SelectionMode> = _selectionMode.asStateFlow()

    private val _selectedUris = MutableStateFlow<Set<Uri>>(emptySet())
    val selectedUris: StateFlow<Set<Uri>> = _selectedUris.asStateFlow()

    private val _clipboard = MutableStateFlow<ClipboardState?>(null)
    val clipboard: StateFlow<ClipboardState?> = _clipboard.asStateFlow()

    private val _lastUndoBatchId = MutableStateFlow<String?>(null)
    val lastUndoBatchId: StateFlow<String?> = _lastUndoBatchId.asStateFlow()

    private val _lastUndoCount = MutableStateFlow(0)
    val lastUndoCount: StateFlow<Int> = _lastUndoCount.asStateFlow()

    private val _navigationStack = mutableListOf<Uri?>()
    private val scrollPositions = HashMap<String, Pair<Int, Int>>()
    private var rawDirectoryFiles: List<FileItem> = emptyList()
    private var currentDisplayPath: String = ""
    private var highlightFileName: String? = null
    private var loadJob: Job? = null
    private var sortJob: Job? = null
    private var loadGeneration: Long = 0L

    init {
        initialize()
    }

    private fun initialize() {
        // Bind settings collection to componentScope to avoid leaking a detached CoroutineScope
        settingsManager
            .settingsState
            .onEach { state ->
                _settingsState = state
            }
            .launchIn(componentScope)

        componentScope.launch {
            if (initialUri != null) {
                val isDirectory = when {
                    initialUri.scheme == "content" && DocumentsContract.isTreeUri(initialUri) -> true
                    initialUri.scheme == "file" -> {
                        val f = initialUri.path?.let { File(it) }
                        f != null && f.isDirectory
                    }
                    else -> fileHelper.isDirectoryUri(initialUri)
                }
                if (isDirectory) {
                    loadDirectory(initialUri)
                } else {
                    val result = fileHelper.findFileDirectory(initialUri)
                    result.fold(
                        onSuccess = { (directoryUri, fileName) ->
                            highlightFileName = fileName
                            recordRecent(initialUri, fileName, RecentAccessRepository.TYPE_FILE)
                            loadDirectory(directoryUri)
                        },
                        onFailure = {
                            ActionUtils.showToast(AppContext.getString(R.string.file_not_found))
                            loadDirectory(null)
                        }
                    )
                }
                return@launch
            }

            when (prefs.loadLastDestination()) {
                NavDestination.RECENTS -> openRecents()
                NavDestination.WORKSPACE -> openWorkspace()
                NavDestination.HOME, null -> {
                    _navDestination.value = NavDestination.HOME
                    loadDirectory(null)
                }
            }
        }
    }

    /**
     * Loads files from the specified directory URI, cancelling any in-flight load or sort job
     * and gating state commits on [loadGeneration] to completely prevent stale overwrites.
     */
    fun loadDirectory(uri: Uri?) {
        loadJob?.cancel()
        sortJob?.cancel()
        val generation = ++loadGeneration
        loadJob = componentScope.launch {
            _state.value = FileBrowserState.Loading
            _currentUri.value = uri

            val result = fileHelper.loadFilesFromUri(uri)
            if (generation != loadGeneration) return@launch

            result.fold(
                onSuccess = { files ->
                    if (uri != null) {
                        recordRecent(uri, fileHelper.getDisplayPath(uri), RecentAccessRepository.TYPE_FOLDER)
                    }

                    val targetHighlight = highlightFileName
                    highlightFileName = null
                    val showHidden = _showHiddenFiles.value
                    val config = _sortConfig.value
                    val selected = _selectedUris.value

                    val prepared = withContext(defaultDispatcher) {
                        val highlighted = if (targetHighlight != null) {
                            files.map { file ->
                                if (file.name == targetHighlight) file.copy(isHighlighted = true) else file
                            }
                        } else {
                            files
                        }
                        val path = fileHelper.getDisplayPath(uri)
                        val crumbs = computeBreadcrumbs(uri)
                        val visible = filterAndSortFiles(highlighted, showHidden, config, selected)
                        PreparedDirectory(highlighted, visible, path, crumbs)
                    }
                    if (generation != loadGeneration) return@launch

                    rawDirectoryFiles = prepared.rawFiles
                    currentDisplayPath = prepared.displayPath
                    _breadcrumbs.value = prepared.breadcrumbs
                    rebuildNavigationStack(uri)
                    _state.value = if (prepared.visibleFiles.isEmpty()) {
                        FileBrowserState.Empty(prepared.displayPath)
                    } else {
                        FileBrowserState.Success(prepared.visibleFiles, prepared.displayPath)
                    }
                },
                onFailure = { error ->
                    if (generation != loadGeneration) return@launch
                    _state.value = FileBrowserState.Error(
                        message = error.message ?: "Unknown error",
                        throwable = error
                    )
                }
            )
        }
    }

    /**
     * Re-applies hidden file filtering, sorting, and selection flags purely in memory
     * under a dedicated [sortJob] guarded by [loadGeneration].
     */
    private fun applyFilterAndSortInMemory() {
        sortJob?.cancel()
        val generation = loadGeneration
        val snapshotPath = currentDisplayPath
        val snapshotRaw = rawDirectoryFiles
        val showHidden = _showHiddenFiles.value
        val config = _sortConfig.value
        val selected = _selectedUris.value

        sortJob = componentScope.launch {
            val processed = withContext(defaultDispatcher) {
                filterAndSortFiles(snapshotRaw, showHidden, config, selected)
            }
            if (generation != loadGeneration || _navDestination.value == NavDestination.RECENTS) {
                return@launch
            }
            _state.value = if (processed.isEmpty()) {
                FileBrowserState.Empty(snapshotPath)
            } else {
                FileBrowserState.Success(processed, snapshotPath)
            }
        }
    }

    private fun filterAndSortFiles(
        raw: List<FileItem>,
        showHidden: Boolean,
        config: SortConfig,
        selected: Set<Uri>,
    ): List<FileItem> {
        val visible = if (showHidden) raw else raw.filter { !it.name.startsWith(".") }
        val sorted = FileSorter.sort(visible, config)
        return if (selected.isNotEmpty()) {
            sorted.map { it.copy(isSelected = it.uri in selected) }
        } else {
            sorted
        }
    }

    private data class PreparedDirectory(
        val rawFiles: List<FileItem>,
        val visibleFiles: List<FileItem>,
        val displayPath: String,
        val breadcrumbs: List<Pair<String, Uri?>>,
    )

    fun saveScrollPosition(directoryKey: String, index: Int, offset: Int) {
        if (directoryKey.isNotEmpty()) {
            scrollPositions[directoryKey] = index to offset
        }
    }

    fun getScrollPosition(directoryKey: String): Pair<Int, Int>? {
        return scrollPositions[directoryKey]
    }

    private fun rebuildNavigationStack(currentUri: Uri?) {
        _navigationStack.clear()
        if (currentUri == null) {
            _navigationStack.add(null)
            return
        }
        val chain = mutableListOf<Uri?>()
        var uri: Uri? = currentUri
        while (uri != null) {
            chain.add(0, uri)
            uri = fileHelper.getParentUri(uri)
        }
        chain.add(0, null)
        _navigationStack.addAll(chain)
    }

    fun enterSelectionMode(multi: Boolean) {
        _selectionMode.value = if (multi) SelectionMode.MULTI else SelectionMode.SINGLE
        refreshSelectionInState()
    }

    fun exitSelectionMode() {
        _selectionMode.value = SelectionMode.NONE
        _selectedUris.value = emptySet()
        refreshSelectionInState()
    }

    fun toggleSelect(uri: Uri) {
        if (_selectionMode.value == SelectionMode.NONE) {
            _selectionMode.value = SelectionMode.MULTI
        }

        _selectedUris.value = when (_selectionMode.value) {
            SelectionMode.SINGLE -> setOf(uri)
            SelectionMode.MULTI -> {
                val current = _selectedUris.value
                if (uri in current) current - uri else current + uri
            }
            SelectionMode.NONE -> emptySet()
        }

        refreshSelectionInState()
    }

    fun clearSelection() {
        _selectedUris.value = emptySet()
        refreshSelectionInState()
    }

    fun selectAll() {
        val currentState = _state.value
        if (currentState is FileBrowserState.Success) {
            _selectionMode.value = SelectionMode.MULTI
            _selectedUris.value = currentState.files.mapTo(mutableSetOf()) { it.uri }
            refreshSelectionInState()
        }
    }

    fun invertSelection() {
        val currentState = _state.value
        if (currentState is FileBrowserState.Success) {
            val current = _selectedUris.value
            val inverted = currentState.files
                .filter { it.uri !in current }
                .mapTo(mutableSetOf()) { it.uri }
            if (inverted.isEmpty()) {
                exitSelectionMode()
            } else {
                _selectionMode.value = SelectionMode.MULTI
                _selectedUris.value = inverted
                refreshSelectionInState()
            }
        }
    }

    private fun refreshSelectionInState() {
        val currentState = _state.value
        if (currentState is FileBrowserState.Success) {
            val selected = _selectedUris.value
            _state.value = currentState.copy(
                files = currentState.files.map { it.copy(isSelected = it.uri in selected) }
            )
        }
    }

    fun copySelectedToClipboard() {
        val uris = _selectedUris.value.toList()
        if (uris.isEmpty()) return
        _clipboard.value = ClipboardState(ClipboardAction.COPY, uris)
        exitSelectionMode()
    }

    fun cutSelectedToClipboard() {
        val uris = _selectedUris.value.toList()
        if (uris.isEmpty()) return
        _clipboard.value = ClipboardState(ClipboardAction.MOVE, uris)
        exitSelectionMode()
    }

    fun clearClipboard() {
        _clipboard.value = null
    }

    suspend fun pasteClipboardToCurrentDir(): Result<Int> {
        val clip = _clipboard.value ?: return Result.success(0)
        val destDir = _currentUri.value ?: Uri.fromFile(Environment.getExternalStorageDirectory())
        return runCatching {
            var count = 0
            for (uri in clip.uris) {
                when (clip.action) {
                    ClipboardAction.COPY -> fileHelper.copy(source = uri, destDir = destDir).getOrThrow()
                    ClipboardAction.MOVE -> fileHelper.move(source = uri, destDir = destDir).getOrThrow()
                }
                count++
            }
            if (clip.action == ClipboardAction.MOVE) {
                _clipboard.value = null
            }
            refresh()
            count
        }
    }

    suspend fun createFolder(folderName: String): Result<Uri> {
        val destDir = _currentUri.value
        return fileHelper.createFolder(destDir, folderName.trim()).onSuccess {
            refresh()
        }
    }

    suspend fun deleteSelected(): Result<Unit> {
        val uris = _selectedUris.value.toList()
        if (uris.isEmpty()) return Result.success(Unit)

        return runCatching {
            uris.forEach { uri ->
                fileHelper.delete(uri).getOrThrow()
            }
            exitSelectionMode()
            refresh()
        }
    }

    suspend fun renameSingleSelected(newName: String): Result<Unit> {
        val uri = _selectedUris.value.singleOrNull() ?: return Result.failure(
            IllegalStateException("rename requires exactly one selected item")
        )

        return runCatching {
            val newUri = fileHelper.rename(uri, newName).getOrThrow()
            _selectedUris.value = setOf(newUri)
            refresh()
        }
    }

    fun buildBatchRenamePlan(
        targetItems: List<FileItem>,
        rule: BatchRenameRule,
        excludedIds: Set<String> = emptySet(),
    ): BatchRenamePlan {
        val sources = targetItems.map { item ->
            BatchRenameSource(
                id = item.uri.toString(),
                name = item.name,
                isDirectory = item.isDirectory,
                lastModifiedMillis = item.lastModified.time,
            )
        }
        val siblingNames = rawDirectoryFiles.mapTo(mutableSetOf()) { it.name }
        return BatchRenameEngine.plan(
            sources = sources,
            rule = rule,
            existingDirectoryNames = siblingNames,
            excludedIds = excludedIds,
        )
    }

    suspend fun executeBatchRename(
        plan: BatchRenamePlan,
        targetItems: List<FileItem>,
    ): BatchRenameExecutionResult {
        val uriById = targetItems.associate { it.uri.toString() to it.uri }
        val result = batchRenameExecutor.execute(plan, uriById)
        if (result.batchId != null && result.entries.isNotEmpty()) {
            _lastUndoBatchId.value = result.batchId
            _lastUndoCount.value = result.entries.size
            if (result.failedCount == 0) {
                exitSelectionMode()
            }
            refresh()
        } else if (result.failedCount > 0) {
            refresh()
        }
        return result
    }

    suspend fun undoLastBatchRename(): BatchRenameExecutionResult {
        val batchId = _lastUndoBatchId.value
        val result = batchRenameExecutor.undo(batchId)
        if (result.failedCount == 0) {
            _lastUndoBatchId.value = null
            _lastUndoCount.value = 0
        } else if (result.batchId != null && result.entries.isNotEmpty()) {
            // Switch UI undo target to the new recovery transaction so retries never replay restored items
            _lastUndoBatchId.value = result.batchId
            _lastUndoCount.value = result.entries.size
        } else {
            _lastUndoBatchId.value = null
            _lastUndoCount.value = 0
        }
        refresh()
        return result
    }

    fun dismissUndoBanner() {
        _lastUndoBatchId.value = null
        _lastUndoCount.value = 0
    }

    suspend fun getCreatedAt(uri: Uri): Date? = fileHelper.getCreatedAt(uri)

    fun openHome() {
        prefs.saveLastDestination(NavDestination.HOME)
        switchRootDestination(NavDestination.HOME, null)
    }

    fun openRecents() {
        loadJob?.cancel()
        sortJob?.cancel()
        val generation = ++loadGeneration
        prefs.saveLastDestination(NavDestination.RECENTS)

        _navDestination.value = NavDestination.RECENTS
        _navigationStack.clear()
        _currentUri.value = null

        loadJob = componentScope.launch {
            val entities = recentAccessRepository.getAll(RecentAccessRepository.DEFAULT_LIMIT)
            if (generation != loadGeneration) return@launch
            val items = entities.map { entity ->
                FileBrowserState.RecentItem(
                    uri = Uri.parse(entity.uri),
                    title = entity.displayName,
                    subtitle = entity.pathHint ?: fileHelper.getDisplayPath(Uri.parse(entity.uri)),
                    accessType = entity.accessType
                )
            }
            _state.value = if (items.isEmpty()) {
                FileBrowserState.RecentsEmpty
            } else {
                FileBrowserState.Recents(items)
            }
        }
    }

    fun openWorkspace() {
        prefs.saveLastDestination(NavDestination.WORKSPACE)

        val uri = prefs.loadLastWorkspaceUri()
            ?: FileBrowserConfig.workspaceRootUriProvider(context)
        prefs.saveLastWorkspaceUri(uri)

        if (uri == null) {
            switchRootDestination(NavDestination.HOME, null)
        } else {
            switchRootDestination(NavDestination.WORKSPACE, uri)
        }
    }

    fun openTree(uri: Uri) {
        prefs.saveLastDestination(NavDestination.WORKSPACE)
        prefs.saveLastWorkspaceUri(uri)
        switchRootDestination(NavDestination.WORKSPACE, uri)
    }

    fun navigateUp() {
        val crumbs = _breadcrumbs.value
        val current = _currentUri.value
        val currentIndex = crumbs.indexOfLast { it.second == current }

        if (currentIndex > 0) {
            val parentBreadcrumb = crumbs[currentIndex - 1]
            loadDirectory(parentBreadcrumb.second)
        } else if (current != null) {
            loadDirectory(null)
        }
    }

    fun navigateBack(): Boolean {
        if (_navigationStack.size > 1) {
            _navigationStack.removeAt(_navigationStack.lastIndex)
            val previousUri = _navigationStack.lastOrNull()
            loadDirectory(previousUri)
            return true
        }
        return false
    }

    private fun recordRecent(uri: Uri, displayName: String, accessType: String) {
        componentScope.launch {
            recentAccessRepository.recordAccess(
                uri = uri.toString(),
                displayName = displayName,
                accessType = accessType,
                pathHint = fileHelper.getDisplayPath(uri),
            )
        }
    }

    fun openUri(uri: Uri) {
        componentScope.launch {
            if (fileHelper.isDirectoryUri(uri)) {
                recordRecent(uri, fileHelper.getDisplayPath(uri), RecentAccessRepository.TYPE_FOLDER)
                loadDirectory(uri)
            } else {
                val name = fileHelper.getDisplayName(uri)
                recordRecent(uri, name, RecentAccessRepository.TYPE_FILE)
                contentRouter.route(
                    uri = uri,
                    context = context,
                    onNavigate = onNavigate,
                    allSiblings = emptyList(),
                    fallbackToExternal = true
                )
            }
        }
    }

    fun openRecent(uri: Uri) {
        _navDestination.value = NavDestination.RECENTS
        openUri(uri)
    }

    fun clearRecents() {
        componentScope.launch {
            recentAccessRepository.clearAll()
            if (_navDestination.value == NavDestination.RECENTS) {
                openRecents()
            }
        }
    }

    fun onItemClick(item: FileItem) {
        if (_selectionMode.value != SelectionMode.NONE) {
            toggleSelect(item.uri)
            return
        }

        if (item.isDirectory) {
            recordRecent(item.uri, item.name, RecentAccessRepository.TYPE_FOLDER)
            loadDirectory(item.uri)
        } else {
            recordRecent(item.uri, item.name, RecentAccessRepository.TYPE_FILE)
            val currentFiles = (_state.value as? FileBrowserState.Success)?.files.orEmpty()
            val siblings = when {
                item.mimeType?.startsWith("image/") == true -> currentFiles
                    .filter { it.mimeType?.startsWith("image/") == true }
                item.mimeType?.startsWith("audio/") == true -> currentFiles
                    .filter { it.mimeType?.startsWith("audio/") == true }
                item.mimeType?.startsWith("video/") == true -> currentFiles
                    .filter { it.mimeType?.startsWith("video/") == true }
                else -> emptyList()
            }.map { it.uri }
            contentRouter.route(
                uri = item.uri,
                context = context,
                onNavigate = onNavigate,
                allSiblings = siblings,
                fallbackToExternal = true
            )
        }
    }

    fun onItemLongClick(item: FileItem) {
        if (_selectionMode.value == SelectionMode.NONE) {
            _selectionMode.value = SelectionMode.MULTI
        }
        toggleSelect(item.uri)
    }

    fun openSelectedWithSystemChooser() {
        val selected = _selectedUris.value.singleOrNull() ?: return
        val currentState = _state.value
        if (currentState !is FileBrowserState.Success) return

        val fileItem = currentState.files.firstOrNull { it.uri == selected } ?: return
        if (fileItem.isDirectory) return

        val imageSiblings = if (fileItem.mimeType?.startsWith("image/") == true) {
            currentState.files
                .filter { it.mimeType?.startsWith("image/") == true }
                .map { it.uri }
        } else {
            emptyList()
        }
        contentRouter.route(
            uri = fileItem.uri,
            context = context,
            onNavigate = onNavigate,
            allSiblings = imageSiblings,
            fallbackToExternal = true
        )
    }

    fun isSelectionMode(): Boolean = _selectionMode.value != SelectionMode.NONE

    private fun switchRootDestination(
        destination: NavDestination,
        rootUri: Uri?
    ) {
        exitSelectionMode()
        _navDestination.value = destination
        _navigationStack.clear()
        _currentUri.value = rootUri
        loadDirectory(rootUri)
    }

    fun getCurrentPath(): String {
        return when (val s = _state.value) {
            is FileBrowserState.Success -> s.currentPath
            is FileBrowserState.Empty -> s.currentPath
            else -> fileHelper.getDisplayPath(_currentUri.value)
        }
    }

    private fun computeBreadcrumbs(targetUri: Uri?): List<Pair<String, Uri?>> {
        val result = mutableListOf<Pair<String, Uri?>>()
        if (targetUri == null) {
            result.add(context.getString(com.wanbaohe.file.browser.R.string.root_path) to null)
            return result
        }

        val parentChain = mutableListOf<Uri?>()
        var uri: Uri? = targetUri
        while (uri != null) {
            parentChain.add(0, uri)
            uri = fileHelper.getParentUri(uri)
        }

        result.add(context.getString(com.wanbaohe.file.browser.R.string.root_path) to null)

        val primaryStoragePath = Environment.getExternalStorageDirectory().absolutePath

        for (pathUri in parentChain) {
            val path = fileHelper.getDisplayPath(pathUri)
            if (path == primaryStoragePath) continue
            if (primaryStoragePath.startsWith("$path/") || path == "/storage" || path == "/storage/emulated") {
                continue
            }
            if (path == "/" || path.isEmpty()) continue

            val segments = path.split("/").filter { it.isNotEmpty() }
            if (segments.isEmpty()) continue

            val displayName = segments.lastOrNull() ?: continue
            if (displayName.isBlank() || (displayName.length == 1 && displayName[0].isDigit())) {
                continue
            }

            result.add(displayName to pathUri)
        }

        return result
    }

    fun navigateToUri(uri: Uri?) {
        loadDirectory(uri)
    }

    fun getWorkspaceRootUriOrNull(): Uri? =
        settingsState.saveFolderUri?.toUri() ?: FileBrowserConfig.workspaceRootUriProvider(context)

    fun toggleViewMode() {
        val newMode = if (_viewMode.value == FileBrowserViewMode.LIST) {
            FileBrowserViewMode.GRID
        } else {
            FileBrowserViewMode.LIST
        }
        _viewMode.value = newMode
        prefs.saveViewMode(newMode)
    }

    fun toggleShowHiddenFiles() {
        val next = !_showHiddenFiles.value
        _showHiddenFiles.value = next
        prefs.saveShowHiddenFiles(next)
        if (_state.value is FileBrowserState.Success || _state.value is FileBrowserState.Empty) {
            applyFilterAndSortInMemory()
        }
    }

    fun changeSortType(type: SortType) {
        val currentConfig = _sortConfig.value
        val nextConfig = if (currentConfig.type == type) {
            currentConfig.toggleOrder()
        } else {
            currentConfig.copy(type = type, order = SortOrder.ASCENDING)
        }
        _sortConfig.value = nextConfig
        prefs.saveSortConfig(nextConfig)
        if (_state.value is FileBrowserState.Success || _state.value is FileBrowserState.Empty) {
            applyFilterAndSortInMemory()
        }
    }

    fun refresh() {
        loadDirectory(_currentUri.value)
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            onNavigate: (Screen) -> Unit
        ): FileBrowserComponent
    }
}
