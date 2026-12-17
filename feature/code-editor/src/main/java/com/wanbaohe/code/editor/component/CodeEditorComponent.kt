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

package com.wanbaohe.code.editor.component

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.instancekeeper.InstanceKeeper
import com.arkivanov.essenty.instancekeeper.getOrCreate
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.common.editor.EditorDraftRepository
import com.shifenmiao.common.recent.RecentAccessRepository
import com.shifenmiao.core.R
import com.shifenmiao.database.data_draft.DataDraftHelper
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.event.EditorResultEvent
import com.t8rin.imagetoolbox.core.data.utils.getPath
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.domain.saving.FilenameCreator
import com.wanbaohe.code.editor.CodeEditorDataStore
import com.wanbaohe.codeeditor.CodeLanguage
import com.wanbaohe.common.editor.EDITOR_RECENT_QUERY_LIMIT
import com.wanbaohe.common.editor.EditorRecentFileItem
import com.wanbaohe.common.editor.EditorUnsavedDraftItem
import com.wanbaohe.common.editor.isEditorUriReadable
import com.wanbaohe.common.editor.resolveExtension
import com.wanbaohe.common.editor.takePersistableEditorPermission
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 代码编辑器 UI 状态
 */
@Immutable
data class CodeEditorUiState(
    val isLandingMode: Boolean = false,
    val content: String = "",
    val fileName: String? = null,
    val fileUri: Uri? = null,
    val language: CodeLanguage = CodeLanguage.PlainText,
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val isLoading: Boolean = false,
    /** file:// 加载失败(无读权限)标记,驱动统一授权引导;成功加载/新建时复位 */
    val loadFailed: Boolean = false,
    val loadFailedUri: Uri? = null,
    val editDraftId: Long = 0L,
    val editTitle: String? = null,
    val loadVersion: Int = 0,
    val unsavedNewDraft: EditorUnsavedDraftItem? = null,
    val unreadableRecentItem: EditorRecentFileItem? = null,
    val historyList: List<EditorRecentFileItem> = emptyList(),
)

/**
 * 可被代码编辑器打开的文件扩展名白名单（用于在历史记录中过滤）
 */
private val TEXT_EXTENSIONS = setOf(
    "txt", "log", "json", "xml", "yaml", "yml",
    "css", "scss", "js", "jsx", "mjs", "ts", "tsx",
    "kt", "kts", "java", "py", "rb", "go", "rs",
    "c", "cpp", "h", "hpp", "sh", "bash", "zsh",
    "conf", "ini", "cfg", "properties", "gradle", "toml",
    "csv", "config", "gitignore", "editorconfig",
    "sql", "dart", "md", "markdown", "mdown", "html", "htm", "xhtml"
)

private const val NEW_FILE_DRAFT_KEY = "code_editor_new_file"

/**
 * 内存快照（用于配置变更恢复当前文档与工作台状态）
 */
private data class CodeDraftState(
    val isLandingMode: Boolean,
    val content: String,
    val fileName: String?,
    val fileUri: String?,
    val language: CodeLanguage,
    val isDirty: Boolean,
)

/**
 * 代码编辑器 Component
 *
 * - 无参直达进入启动工作台（新建空白 / 打开文件 / 继续未保存草稿 / 最近编辑）
 * - 文件 I/O（loadFile / saveToExistingFile / saveToNewFile / newFile）
 * - 历史记录（实时观察 [RecentAccessRepository]，与项目共用）
 * - 草稿自动保存（共享 MMKV 持久草稿 + dirty 标记）
 * - editDraftId 模式（基于 [CodeEditorDataStore]，保存后通过 EventBus 回传）
 */
@Suppress("LongParameterList", "TooManyFunctions")
class CodeEditorComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted("editDraftId") val editDraftId: Long,
    @Assisted("editTitle") val editTitle: String?,
    @Assisted val onGoBack: () -> Unit,
    private val recentAccessRepository: RecentAccessRepository,
    private val filenameCreator: FilenameCreator,
    private val dataDraftHelper: DataDraftHelper,
    private val draftRepository: EditorDraftRepository,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private class DraftHolder(var draft: CodeDraftState?) : InstanceKeeper.Instance

    private val draftHolder: DraftHolder =
        componentContext.instanceKeeper.getOrCreate("CodeEditorComponent.draft") {
            DraftHolder(draft = null)
        }

    private val restoredDraft: CodeDraftState? = draftHolder.draft
    private val startedFromLanding: Boolean = initialUri == null && editDraftId == 0L
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L
    @Volatile
    private var matchingHistoryUris: List<String> = emptyList()

    private val _uiState = MutableStateFlow(
        restoredDraft?.let {
            CodeEditorUiState(
                isLandingMode = it.isLandingMode,
                content = it.content,
                fileName = it.fileName,
                fileUri = it.fileUri?.let { uriStr -> runCatching { Uri.parse(uriStr) }.getOrNull() },
                language = it.language,
                isDirty = it.isDirty,
                editDraftId = editDraftId,
                editTitle = editTitle,
                unsavedNewDraft = loadNewDraftPreview(),
            )
        } ?: CodeEditorUiState(
            isLandingMode = startedFromLanding,
            fileName = initialUri?.lastPathSegment,
            fileUri = initialUri,
            language = CodeLanguage.fromFileName(initialUri?.lastPathSegment ?: editTitle),
            isLoading = initialUri != null || editDraftId != 0L,
            editDraftId = editDraftId,
            editTitle = editTitle,
            unsavedNewDraft = if (startedFromLanding) loadNewDraftPreview() else null,
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        componentContext.lifecycle.doOnDestroy {
            if (editDraftId != 0L) {
                CoroutineScope(Dispatchers.IO).launch {
                    CodeEditorDataStore.clear(dataDraftHelper, editDraftId)
                }
            }
        }

        // 保存状态到内存（应对配置变更）
        componentScope.launch {
            uiState.collect { state ->
                if (!state.isLoading && !state.loadFailed) {
                    draftHolder.draft = CodeDraftState(
                        isLandingMode = state.isLandingMode,
                        content = state.content,
                        fileName = state.fileName,
                        fileUri = state.fileUri?.toString(),
                        language = state.language,
                        isDirty = state.isDirty,
                    )
                }
            }
        }

        // 实时观察共享最近文件仓库（放大查询上限后再过滤，避免被其他模块记录挤出）
        recentAccessRepository.observeByType(
            type = RecentAccessRepository.TYPE_FILE,
            limit = EDITOR_RECENT_QUERY_LIMIT,
        )
            .onEach { entities ->
                val matching = entities.filter {
                    it.resolveExtension(TEXT_EXTENSIONS) in TEXT_EXTENSIONS
                }
                matchingHistoryUris = matching.map { it.uri }
                val filtered = matching
                    .take(RecentAccessRepository.DEFAULT_LIMIT)
                    .map { entity ->
                        val ext = entity.resolveExtension(TEXT_EXTENSIONS)
                        val badge = CodeLanguage.fromFileName("file.$ext").shortLabel
                        EditorRecentFileItem(
                            uri = entity.uri,
                            displayName = entity.displayName,
                            pathHint = entity.pathHint,
                            accessedAt = entity.accessedAt,
                            badge = badge,
                        )
                    }
                _uiState.update { it.copy(historyList = filtered) }
            }
            .launchIn(componentScope)

        when {
            restoredDraft == null && initialUri != null -> {
                loadFile(AppContext.getContext(), initialUri)
            }
            restoredDraft == null && editDraftId != 0L -> {
                componentScope.launch(ioDispatcher) {
                    val initialText = CodeEditorDataStore.get(dataDraftHelper, editDraftId) ?: ""
                    withContext(Dispatchers.Main) {
                        _uiState.update {
                            it.copy(
                                content = initialText,
                                language = CodeLanguage.fromFileName(editTitle),
                                isLoading = false,
                                loadVersion = it.loadVersion + 1,
                            )
                        }
                    }
                }
            }
        }
    }

    // ── 启动工作台动作 ─────────────────────────────────────

    private fun cancelPendingLoad(): Long {
        loadJob?.cancel()
        loadJob = null
        return ++loadGeneration
    }

    fun shouldReturnToLandingOnBack(): Boolean =
        startedFromLanding && !_uiState.value.isLandingMode

    fun returnToLanding() {
        cancelPendingLoad()
        _uiState.update {
            it.copy(
                isLandingMode = true,
                content = "",
                fileName = null,
                fileUri = null,
                language = CodeLanguage.PlainText,
                isDirty = false,
                isLoading = false,
                loadFailed = false,
                loadFailedUri = null,
                unsavedNewDraft = loadNewDraftPreview(),
            )
        }
    }

    fun startBlankDocument() {
        cancelPendingLoad()
        draftRepository.clear(NEW_FILE_DRAFT_KEY)
        _uiState.update {
            it.copy(
                isLandingMode = false,
                content = "",
                fileName = null,
                fileUri = null,
                language = CodeLanguage.PlainText,
                isDirty = false,
                isLoading = false,
                loadFailed = false,
                loadFailedUri = null,
                unsavedNewDraft = null,
                loadVersion = it.loadVersion + 1,
            )
        }
    }

    fun continueUnsavedNewDraft() {
        cancelPendingLoad()
        val draft = draftRepository.load(NEW_FILE_DRAFT_KEY)
        if (draft == null || draft.text.isBlank()) {
            startBlankDocument()
            return
        }
        _uiState.update {
            it.copy(
                isLandingMode = false,
                content = draft.text,
                fileName = null,
                fileUri = null,
                language = CodeLanguage.PlainText,
                isDirty = true,
                isLoading = false,
                loadFailed = false,
                loadFailedUri = null,
                loadVersion = it.loadVersion + 1,
            )
        }
    }

    fun discardUnsavedNewDraft() {
        draftRepository.clear(NEW_FILE_DRAFT_KEY)
        _uiState.update { it.copy(unsavedNewDraft = null) }
    }

    fun openRecentFile(context: Context, item: EditorRecentFileItem) {
        val targetUri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: run {
            _uiState.update { it.copy(unreadableRecentItem = item) }
            return
        }
        val generation = cancelPendingLoad()
        loadJob = componentScope.launch(ioDispatcher) {
            val readable = isEditorUriReadable(context, targetUri)
            withContext(Dispatchers.Main) {
                if (generation != loadGeneration) return@withContext
                if (readable) {
                    loadFile(context, targetUri)
                } else {
                    _uiState.update { it.copy(unreadableRecentItem = item) }
                }
            }
        }
    }

    fun dismissUnreadableRecentDialog() {
        _uiState.update { it.copy(unreadableRecentItem = null) }
    }

    fun removeRecentFile(uri: String) {
        if (_uiState.value.unreadableRecentItem?.uri == uri) {
            _uiState.update { it.copy(unreadableRecentItem = null) }
        }
        componentScope.launch(ioDispatcher) {
            recentAccessRepository.remove(uri)
        }
    }

    private fun loadNewDraftPreview(): EditorUnsavedDraftItem? {
        val draft = draftRepository.load(NEW_FILE_DRAFT_KEY) ?: return null
        if (draft.text.isBlank() || draft.text == draft.originalText) return null
        val preview = draft.text
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.take(80)
            .orEmpty()
        return EditorUnsavedDraftItem(previewText = preview)
    }

    // ── 文件加载 ──────────────────────────────────────────

    /**
     * 加载文件
     */
    @Suppress("TooGenericExceptionCaught")
    fun loadFile(context: Context, uri: Uri) {
        val generation = cancelPendingLoad()
        _uiState.update {
            it.copy(
                isLandingMode = false,
                content = "",
                fileName = null,
                fileUri = null,
                language = CodeLanguage.PlainText,
                isDirty = false,
                isLoading = true,
                loadFailed = false,
                loadFailedUri = null,
                unreadableRecentItem = null,
            )
        }
        loadJob = componentScope.launch(ioDispatcher) {
            try {
                takePersistableEditorPermission(context, uri)
                val content = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    inputStream.bufferedReader().readText()
                } ?: ""
                val displayName = resolveFileName(uri)
                val language = CodeLanguage.fromFileName(displayName)
                if (generation != loadGeneration) return@launch
                withContext(Dispatchers.Main) {
                    if (generation != loadGeneration) return@withContext
                    _uiState.update {
                        it.copy(
                            isLandingMode = false,
                            content = content,
                            fileName = displayName,
                            fileUri = uri,
                            language = language,
                            isDirty = false,
                            isLoading = false,
                            loadFailed = false,
                            loadFailedUri = null,
                            loadVersion = it.loadVersion + 1,
                        )
                    }
                }
                recordRecent(uri, displayName)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (generation != loadGeneration) return@withContext
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadFailed = uri.scheme == "file",
                            loadFailedUri = uri.takeIf { u -> u.scheme == "file" },
                        )
                    }
                    AppToastHost.showToast(
                        e.message ?: AppContext.getString(R.string.error_message)
                    )
                }
            }
        }
    }

    // ── 文件保存 ──────────────────────────────────────────

    /**
     * 覆盖保存到已有文件
     */
    @Suppress("TooGenericExceptionCaught")
    fun saveToExistingFile(
        context: Context,
        content: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (_uiState.value.isSaving) return
        val uri = _uiState.value.fileUri ?: run {
            onFailure("no file uri")
            return
        }
        val currentDraftKey = draftKey()
        _uiState.update { it.copy(isSaving = true) }
        componentScope.launch(ioDispatcher) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(content.toByteArray(Charsets.UTF_8))
                }
                val displayName = resolveFileName(uri)
                draftRepository.clear(currentDraftKey)
                withContext(Dispatchers.Main) {
                    // 注意：不递增 loadVersion，避免保存后重新 load 编辑器导致光标与滚动位置跳动
                    _uiState.update {
                        it.copy(
                            isDirty = false,
                            isSaving = false,
                            content = content,
                        )
                    }
                }
                recordRecent(uri, displayName)
                withContext(Dispatchers.Main) { onSuccess() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isSaving = false) }
                    onFailure(e.message ?: "save failed")
                }
            }
        }
    }

    /**
     * 保存到新文件（另存为）
     */
    @Suppress("TooGenericExceptionCaught")
    fun saveToNewFile(
        context: Context,
        uri: Uri,
        content: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (_uiState.value.isSaving) return
        val previousDraftKey = draftKey()
        _uiState.update { it.copy(isSaving = true) }
        componentScope.launch(ioDispatcher) {
            try {
                takePersistableEditorPermission(context, uri)
                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(content.toByteArray(Charsets.UTF_8))
                }
                val displayName = resolveFileName(uri)
                val language = CodeLanguage.fromFileName(displayName)
                draftRepository.clear(previousDraftKey)
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            fileName = displayName,
                            fileUri = uri,
                            language = language,
                            content = content,
                            isDirty = false,
                            isSaving = false,
                            unsavedNewDraft = loadNewDraftPreview(),
                        )
                    }
                }
                recordRecent(uri, displayName)
                withContext(Dispatchers.Main) { onSuccess() }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isSaving = false) }
                    onFailure(e.message ?: "save failed")
                }
            }
        }
    }

    /**
     * 基于内容与当前语言生成文件名（扩展名跟语言走，避免一律 .txt）
     */
    fun generateFileNameFromContent(content: String): String {
        _uiState.value.fileName?.let { return it }

        val extension = MimeType.All.fromLanguage(_uiState.value.language.key).toFileExtension()
        val firstLine = content.lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.take(FILE_NAME_SOURCE_CHARS)
            ?.replace(Regex("[\\\\/:*?\"<>|]"), "")
            ?.trim()
            ?.take(FILE_NAME_MAX_CHARS)
            .orEmpty()

        return if (firstLine.isNotBlank()) {
            "$firstLine.$extension"
        } else {
            filenameCreator.constructRandomFilename(extension)
        }
    }

    private fun resolveFileName(uri: Uri): String =
        runCatching { filenameCreator.getFilename(uri.toString()) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "untitled"

    // ── 新建 / 状态 ──────────────────────────────────────

    fun newFile() {
        startBlankDocument()
    }

    fun markAsDirty() {
        _uiState.update { it.copy(isDirty = true) }
    }

    /**
     * 用户从工具坞切换高亮语言：只影响着色与另存为扩展名，不改文件本身。
     */
    fun updateLanguage(language: CodeLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    // ── 历史记录（基于 [RecentAccessRepository]） ─────────

    private fun recordRecent(uri: Uri, displayName: String) {
        componentScope.launch(ioDispatcher) {
            val pathHint = uri.toString().getPath(AppContext.getContext()).takeIf { it.isNotBlank() }
            recentAccessRepository.recordAccess(
                uri = uri.toString(),
                displayName = displayName,
                accessType = RecentAccessRepository.TYPE_FILE,
                pathHint = pathHint,
            )
        }
    }

    /**
     * 清除历史（仅清除文本/代码文件，不影响其他模块）
     */
    fun clearHistory() {
        val urisToRemove = matchingHistoryUris
        if (urisToRemove.isEmpty()) return
        componentScope.launch(ioDispatcher) {
            urisToRemove.forEach { recentAccessRepository.remove(it) }
        }
    }

    // ── Edit 模式（基于 [CodeEditorDataStore]） ──────────

    fun saveEditResult(content: String, onSuccess: () -> Unit) {
        if (editDraftId == 0L) {
            onSuccess()
            return
        }
        componentScope.launch(ioDispatcher) {
            CodeEditorDataStore.update(dataDraftHelper, editDraftId, content)
            withContext(Dispatchers.Main) {
                AppEventBus.emit(EditorResultEvent(editDraftId, content))
                _uiState.update { it.copy(isDirty = false) }
                onSuccess()
            }
        }
    }

    fun isEditMode(): Boolean = editDraftId != 0L

    // ── 未保存草稿（进程被杀后恢复） ─────────────────────

    fun draftKey(): String = when {
        editDraftId != 0L -> "edit_$editDraftId"
        _uiState.value.fileUri != null -> "file_${_uiState.value.fileUri}"
        else -> NEW_FILE_DRAFT_KEY
    }

    suspend fun restoreDraft(): String? = withContext(ioDispatcher) {
        if (isEditMode() || _uiState.value.isLandingMode) return@withContext null
        val key = draftKey()
        val draft = draftRepository.load(key) ?: return@withContext null
        if (draft.originalText != _uiState.value.content) {
            draftRepository.clear(key)
            return@withContext null
        }
        if (draft.text == draft.originalText) {
            draftRepository.clear(key)
            return@withContext null
        }
        draft.text
    }

    suspend fun persistDraft(content: String) = withContext(ioDispatcher) {
        val state = _uiState.value
        if (isEditMode() || state.isLandingMode || state.isLoading) return@withContext
        draftRepository.save(
            draftKey = draftKey(),
            originalText = state.content,
            draftText = content,
        )
    }

    suspend fun clearDraft(key: String = draftKey()) = withContext(ioDispatcher) {
        draftRepository.clear(key)
    }

    fun discardDraft(key: String = draftKey()) {
        draftRepository.clear(key)
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            @Assisted("editDraftId") editDraftId: Long,
            @Assisted("editTitle") editTitle: String?,
            onGoBack: () -> Unit
        ): CodeEditorComponent
    }
}

/** 生成文件名时参考的首行字符数上限。 */
private const val FILE_NAME_SOURCE_CHARS = 30

/** 生成文件名时最终保留的字符数上限。 */
private const val FILE_NAME_MAX_CHARS = 10
