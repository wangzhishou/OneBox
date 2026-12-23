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

package com.wanbaohe.markdown.edit.component

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import com.t8rin.imagetoolbox.core.domain.saving.FilenameCreator
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.wanbaohe.com.string.MarkdownSummary
import com.wanbaohe.common.editor.EDITOR_RECENT_QUERY_LIMIT
import com.wanbaohe.common.editor.EditorRecentFileItem
import com.wanbaohe.common.editor.EditorUnsavedDraftItem
import com.wanbaohe.common.editor.isEditorUriReadable
import com.wanbaohe.common.editor.resolveExtension
import com.wanbaohe.common.editor.takePersistableEditorPermission
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.markdown.edit.EditorDataStore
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
import kotlinx.serialization.Serializable
import com.wanbaohe.markdown.edit.R as MarkdownR

/**
 * Markdown 编辑器 UI 状态
 */
@Immutable
data class MarkdownEditorUiState(
    val isLandingMode: Boolean = false,
    val content: String = "",
    val fileName: String? = null,
    val filePath: String = "",
    val fileUri: Uri? = null,
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    // file:// 直开读权限缺失时置位,UI 据此挂统一授权引导(FileAccessGuidance)
    val loadFailed: Boolean = false,
    val loadFailedUri: Uri? = null,
    val editDraftId: Long = 0L,
    val editTitle: String? = null,
    val isSampleDocument: Boolean = false,
    val loadVersion: Int = 0,
    val unsavedNewDraft: EditorUnsavedDraftItem? = null,
    val unreadableRecentItem: EditorRecentFileItem? = null,
    val historyList: List<EditorRecentFileItem> = emptyList(),
)

/**
 * 可被 Markdown 编辑器打开的扩展名白名单（历史记录过滤用）
 */
private val MARKDOWN_EXTENSIONS = setOf(
    "md", "markdown", "mkd", "mdown", "txt"
)

private const val NEW_FILE_DRAFT_KEY = "markdown_new_file"

/**
 * 草稿状态（用于配置变更恢复）
 */
@Serializable
private data class DraftState(
    val isLandingMode: Boolean = false,
    val content: String,
    val fileName: String?,
    val isDirty: Boolean,
    val filePath: String = "",
    val fileUri: String? = null,
    val isSampleDocument: Boolean = false,
)

/**
 * 纯净的 Markdown 编辑器 Component
 *
 * 功能：
 * - 无参直达进入启动工作台（新建空白 / 打开文件 / 继续未保存草稿 / 最近编辑）
 * - 带 URI 或 editDraftId 直接进入编辑模式
 * - 打开、覆盖保存、另存为 MD 文件及草稿自动保存
 */
@Suppress("LongParameterList", "TooManyFunctions")
class MarkdownEditorComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted("editDraftId") val editDraftId: Long,
    @Assisted("editTitle") val editTitle: String?,
    @Assisted val onGoBack: () -> Unit,
    private val filenameCreator: FilenameCreator,
    private val dataDraftHelper: DataDraftHelper,
    private val recentAccessRepository: RecentAccessRepository,
    private val draftRepository: EditorDraftRepository,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private class DraftHolder(var draft: DraftState?) : InstanceKeeper.Instance

    private val draftStateKey: String = "MarkdownEditorComponent.draft"

    private val draftHolder: DraftHolder =
        componentContext.instanceKeeper.getOrCreate(draftStateKey) { DraftHolder(draft = null) }

    private val restoredDraft: DraftState? = draftHolder.draft
    private val startedFromLanding: Boolean = initialUri == null && editDraftId == 0L
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L
    @Volatile
    private var matchingHistoryUris: List<String> = emptyList()

    private val _uiState = MutableStateFlow(
        restoredDraft?.let {
            MarkdownEditorUiState(
                isLandingMode = it.isLandingMode,
                content = it.content,
                fileName = it.fileName,
                isDirty = it.isDirty,
                filePath = it.filePath,
                fileUri = it.fileUri?.let { uriStr -> runCatching { Uri.parse(uriStr) }.getOrNull() },
                editDraftId = editDraftId,
                editTitle = editTitle,
                isSampleDocument = it.isSampleDocument,
                unsavedNewDraft = loadNewDraftPreview(),
            )
        } ?: MarkdownEditorUiState(
            isLandingMode = startedFromLanding,
            editDraftId = editDraftId,
            editTitle = editTitle,
            isLoading = editDraftId != 0L || initialUri != null,
            unsavedNewDraft = if (startedFromLanding) loadNewDraftPreview() else null,
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        componentContext.lifecycle.doOnDestroy {
            // 组件销毁时清理编辑模式草稿
            if (editDraftId != 0L) {
                CoroutineScope(Dispatchers.IO).launch { dataDraftHelper.deleteById(editDraftId) }
            }
        }

        // 保存状态到内存（应对配置变更）
        componentScope.launch {
            uiState.collect { state ->
                if (!state.isLoading && !state.loadFailed) {
                    draftHolder.draft = DraftState(
                        isLandingMode = state.isLandingMode,
                        content = state.content,
                        fileName = state.fileName,
                        isDirty = state.isDirty,
                        filePath = state.filePath,
                        fileUri = state.fileUri?.toString(),
                        isSampleDocument = state.isSampleDocument,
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
                    it.resolveExtension(MARKDOWN_EXTENSIONS) in MARKDOWN_EXTENSIONS
                }
                matchingHistoryUris = matching.map { it.uri }
                val filtered = matching
                    .take(RecentAccessRepository.DEFAULT_LIMIT)
                    .map { entity ->
                        EditorRecentFileItem(
                            uri = entity.uri,
                            displayName = entity.displayName,
                            pathHint = entity.pathHint,
                            accessedAt = entity.accessedAt,
                        )
                    }
                _uiState.update { it.copy(historyList = filtered) }
            }
            .launchIn(componentScope)

        when {
            restoredDraft == null && editDraftId != 0L -> {
                componentScope.launch(ioDispatcher) {
                    val initialText = EditorDataStore.get(dataDraftHelper, editDraftId) ?: ""
                    withContext(Dispatchers.Main) {
                        _uiState.update {
                            it.copy(
                                content = initialText,
                                isLoading = false,
                                loadVersion = it.loadVersion + 1,
                            )
                        }
                    }
                }
            }

            restoredDraft == null && initialUri != null -> {
                loadFile(AppContext.getContext(), initialUri)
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
                filePath = "",
                fileUri = null,
                isDirty = false,
                isLoading = false,
                isSampleDocument = false,
                loadFailed = false,
                loadFailedUri = null,
                errorMessage = null,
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
                filePath = "",
                fileUri = null,
                isDirty = false,
                isLoading = false,
                isSampleDocument = false,
                loadFailed = false,
                loadFailedUri = null,
                errorMessage = null,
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
                filePath = "",
                fileUri = null,
                isDirty = true,
                isLoading = false,
                isSampleDocument = false,
                loadFailed = false,
                loadFailedUri = null,
                errorMessage = null,
                loadVersion = it.loadVersion + 1,
            )
        }
    }

    fun discardUnsavedNewDraft() {
        draftRepository.clear(NEW_FILE_DRAFT_KEY)
        _uiState.update { it.copy(unsavedNewDraft = null) }
    }

    /**
     * 打开内置 Markdown 示例文档（由启动工作台手动触发，不再强塞给每次新建）
     */
    fun openSampleDocument() {
        val generation = cancelPendingLoad()
        _uiState.update {
            it.copy(
                isLandingMode = false,
                content = "",
                fileName = null,
                filePath = "",
                fileUri = null,
                isDirty = false,
                isLoading = true,
                isSampleDocument = true,
                loadFailed = false,
                loadFailedUri = null,
                errorMessage = null,
            )
        }
        loadJob = componentScope.launch(ioDispatcher) {
            val content = runCatching {
                AppContext.getContext().resources.openRawResource(MarkdownR.raw.markdown_readme)
                    .bufferedReader()
                    .use { it.readText() }
            }.getOrDefault("")
            withContext(Dispatchers.Main) {
                if (generation != loadGeneration) return@withContext
                _uiState.update {
                    it.copy(
                        isLandingMode = false,
                        content = content,
                        fileName = null,
                        filePath = "",
                        fileUri = null,
                        isDirty = false,
                        isLoading = false,
                        isSampleDocument = true,
                        loadFailed = false,
                        loadFailedUri = null,
                        loadVersion = it.loadVersion + 1,
                    )
                }
            }
        }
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

    // ── 编辑与草稿 ─────────────────────────────────────────

    fun markAsDirty() {
        _uiState.update { it.copy(isDirty = true) }
    }

    fun draftKey(): String = when {
        isEditMode() -> "markdown_edit_$editDraftId"
        _uiState.value.fileUri != null -> "markdown_file_${_uiState.value.fileUri}"
        else -> NEW_FILE_DRAFT_KEY
    }

    suspend fun restoreDraft(): String? {
        val state = _uiState.value
        if (state.isLandingMode || state.isSampleDocument) return null
        val key = draftKey()
        val draft = draftRepository.load(key) ?: return null
        val currentContent = state.content
        if (currentContent == draft.text) return null
        if (draft.originalText != currentContent || draft.text == draft.originalText) {
            draftRepository.clear(key)
            return null
        }
        return draft.text
    }

    suspend fun persistDraft(content: String) {
        val state = _uiState.value
        if (state.isLandingMode || state.isLoading || state.isSampleDocument) return
        if (isEditMode()) {
            EditorDataStore.update(dataDraftHelper, editDraftId, content)
        } else {
            draftRepository.save(
                draftKey = draftKey(),
                originalText = state.content,
                draftText = content,
            )
        }
    }

    fun discardDraft() {
        if (!isEditMode() && !_uiState.value.isSampleDocument) {
            draftRepository.clear(draftKey())
        }
    }

    fun discardDraft(key: String) {
        if (!isEditMode()) draftRepository.clear(key)
    }

    // ── 文件 I/O ───────────────────────────────────────────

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
                filePath = "",
                fileUri = null,
                isDirty = false,
                isLoading = true,
                isSampleDocument = false,
                errorMessage = null,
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

                // 使用文章内容摘要作为显示名称
                val summary = MarkdownSummary.derive(content, titleMaxChars = 30)
                val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "untitled.md"
                val displayName = summary.title.ifBlank { fallbackName }

                if (generation != loadGeneration) return@launch
                recordRecent(uri, displayName)

                withContext(Dispatchers.Main) {
                    if (generation != loadGeneration) return@withContext
                    _uiState.update {
                        it.copy(
                            isLandingMode = false,
                            content = content,
                            fileName = displayName,
                            fileUri = uri,
                            filePath = uri.toString().getPath(context),
                            isDirty = false,
                            isLoading = false,
                            isSampleDocument = false,
                            loadVersion = it.loadVersion + 1,
                        )
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    if (generation != loadGeneration) return@withContext
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = AppContext.getString(R.string.error_message),
                            loadFailed = uri.scheme == "file",
                            loadFailedUri = uri.takeIf { u -> u.scheme == "file" },
                        )
                    }
                }
            }
        }
    }

    /**
     * 保存到已有文件（覆盖保存）
     */
    @Suppress("TooGenericExceptionCaught")
    fun saveToExistingFile(
        context: Context,
        content: String,
        onSuccess: (SaveResult.Success) -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (_uiState.value.isSaving) return
        val uri = _uiState.value.fileUri ?: run {
            onFailure(AppContext.getString(R.string.save_failure))
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        componentScope.launch(ioDispatcher) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(content.toByteArray(Charsets.UTF_8))
                }

                val displayName = resolveDocumentFileName(context, uri)

                recordRecent(uri, displayName)
                draftRepository.clear(draftKey())

                withContext(Dispatchers.Main) {
                    // 注意：不递增 loadVersion，避免保存后重新 load 编辑器导致光标与滚动位置跳动
                    _uiState.update {
                        it.copy(
                            content = content,
                            fileName = displayName,
                            isDirty = false,
                            isSaving = false,
                            filePath = uri.toString().getPath(context),
                        )
                    }
                    val savePath = uri.toString().getPath(context)
                    val fileName = displayName
                    onSuccess(
                        SaveResult.Success(
                            fileName = fileName,
                            fileUri = uri.toString(),
                            savingPath = savePath,
                            message = context.getString(
                                com.t8rin.imagetoolbox.core.resources.R.string.saved_to,
                                savePath,
                                fileName
                            )
                        )
                    )
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isSaving = false) }
                    onFailure(AppContext.getString(R.string.save_failure))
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
        onSuccess: (SaveResult.Success) -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (_uiState.value.isSaving) return
        val shouldClearPreviousDraft = !_uiState.value.isSampleDocument
        val previousDraftKey = draftKey()
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        componentScope.launch(ioDispatcher) {
            try {
                takePersistableEditorPermission(context, uri)
                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(content.toByteArray(Charsets.UTF_8))
                }

                val displayName = resolveDocumentFileName(context, uri)

                recordRecent(uri, displayName)
                if (shouldClearPreviousDraft) {
                    draftRepository.clear(previousDraftKey)
                }

                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            content = content,
                            fileName = displayName,
                            fileUri = uri,
                            isDirty = false,
                            isSaving = false,
                            isSampleDocument = false,
                            filePath = uri.toString().getPath(context),
                            unsavedNewDraft = loadNewDraftPreview(),
                        )
                    }
                    val savePath = uri.toString().getPath(context)
                    val fileName = displayName
                    onSuccess(
                        SaveResult.Success(
                            fileName = fileName,
                            fileUri = uri.toString(),
                            savingPath = savePath,
                            message = context.getString(
                                com.t8rin.imagetoolbox.core.resources.R.string.saved_to,
                                savePath,
                                fileName
                            )
                        )
                    )
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isSaving = false) }
                    onFailure(AppContext.getString(R.string.save_failure))
                }
            }
        }
    }

    /**
     * 基于内容生成文件名（保证带 .md 扩展名）
     */
    fun generateFileNameFromContent(content: String): String {
        _uiState.value.fileName?.takeIf { it.isNotBlank() }?.let { existing ->
            val sanitized = existing.replace(Regex("[\\\\/:*?\"<>|]"), "").trim()
            if (sanitized.isNotBlank()) return ensureMarkdownExtension(sanitized)
        }

        val summary = MarkdownSummary.derive(content, titleMaxChars = 60)
        val cleanedTitle = summary.title
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .trim()
        val titleName = truncateAtWordBoundary(cleanedTitle, maxLength = 30)

        return if (titleName.isNotBlank()) {
            ensureMarkdownExtension(titleName)
        } else {
            filenameCreator.constructRandomFilename("md")
        }
    }

    /**
     * 生成 PDF 导出文件名（保证带 .pdf 扩展名）
     */
    fun generatePdfFileNameFromContent(content: String): String {
        val base = generateFileNameFromContent(content)
        val ext = base.substringAfterLast('.', "").lowercase()
        val stem = if (ext in MARKDOWN_EXTENSIONS) base.substringBeforeLast('.') else base
        return "$stem.pdf"
    }

    private fun ensureMarkdownExtension(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext in MARKDOWN_EXTENSIONS) name else "$name.md"
    }

    private fun resolveDocumentFileName(context: Context, uri: Uri): String {
        val providerName = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        val fallbackName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            .orEmpty()
        val rawName = (providerName ?: fallbackName).ifBlank { "untitled.md" }
        val sanitized = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "").trim()
        return ensureMarkdownExtension(sanitized.ifBlank { "untitled.md" })
    }

    private fun truncateAtWordBoundary(value: String, maxLength: Int): String {
        if (value.length <= maxLength) return value
        val window = value.take(maxLength)
        val lastSpace = window.lastIndexOf(' ')
        return (if (lastSpace > 0) window.substring(0, lastSpace) else window).trimEnd(' ', '-', '_')
    }

    /**
     * 重置编辑器（新建空白）
     */
    fun newFile() {
        startBlankDocument()
    }

    /**
     * 清除历史记录（仅清除 Markdown/Text 类型，不影响其他模块）
     */
    fun clearHistory() {
        val urisToRemove = matchingHistoryUris
        if (urisToRemove.isEmpty()) return
        componentScope.launch(ioDispatcher) {
            urisToRemove.forEach { recentAccessRepository.remove(it) }
        }
    }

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

    fun isEditMode(): Boolean = uiState.value.editDraftId != 0L

    fun saveEditResult(content: String, onSuccess: () -> Unit) {
        val draftId = uiState.value.editDraftId
        if (draftId != 0L) {
            componentScope.launch(ioDispatcher) {
                EditorDataStore.update(dataDraftHelper, draftId, content)
                withContext(Dispatchers.Main) {
                    AppEventBus.emit(EditorResultEvent(draftId, content))
                    _uiState.update { it.copy(isDirty = false) }
                    draftHolder.draft = null
                    onSuccess()
                }
            }
        }
    }

    fun hasExistingFile(): Boolean = _uiState.value.fileUri != null

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            @Assisted("editDraftId") editDraftId: Long,
            @Assisted("editTitle") editTitle: String?,
            onGoBack: () -> Unit
        ): MarkdownEditorComponent
    }
}
