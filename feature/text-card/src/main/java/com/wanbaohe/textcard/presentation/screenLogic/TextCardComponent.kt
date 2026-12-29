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

package com.wanbaohe.textcard.presentation.screenLogic

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.common.creation.BackgroundHandoffBus
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.history.DocumentHistory
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.data.service.DefaultTextCardService
import com.wanbaohe.textcard.domain.CustomCanvasStore
import com.wanbaohe.textcard.domain.TextCardExportRenderer
import com.wanbaohe.textcard.domain.TextCardExportService
import com.wanbaohe.textcard.domain.TextCardImportService
import com.wanbaohe.textcard.domain.TextCardPaperRepository
import com.wanbaohe.textcard.domain.TextCardProjectStore
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.CardArchetype
import com.wanbaohe.textcard.domain.model.EditorialPreset
import com.wanbaohe.textcard.domain.model.StationeryPaper
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardExportFormat
import com.wanbaohe.textcard.domain.model.TextCardFontSpan
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.TextCardRole
import com.wanbaohe.textcard.domain.model.TextCardSegment
import com.wanbaohe.textcard.domain.model.TextCardSourceAnchor
import com.wanbaohe.textcard.domain.model.TextCardSourceSelection
import com.wanbaohe.textcard.domain.model.TextStyleSpan
import com.wanbaohe.textcard.domain.model.clearSourceRangeStyles
import com.wanbaohe.textcard.domain.model.isDarkSurface
import com.wanbaohe.textcard.domain.model.normalizedAnchor
import com.wanbaohe.textcard.domain.model.recommendedTextColor
import com.wanbaohe.textcard.domain.model.replaceSourceFonts
import com.wanbaohe.textcard.domain.model.replaceSourceStyles
import com.wanbaohe.textcard.domain.model.replaceSourceText
import com.wanbaohe.textcard.domain.render.CardLayout
import com.wanbaohe.textcard.domain.render.TextCardLayout
import com.wanbaohe.textcard.domain.render.TextCardLayoutEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.launch

enum class EditorPanel {
    Stationery, Content, Layout, Annotation
}

enum class TextCardProjectSaveStatus {
    Dirty, Saving, Saved, Failed
}

private data class TextCardHistoryEntry(
    val document: TextCardDocument,
    val anchor: TextCardSourceAnchor,
)

class TextCardComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialText: String,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    dispatchersHolder: DispatchersHolder,
    exportRenderer: TextCardExportRenderer,
    exportService: TextCardExportService,
    layoutEngine: TextCardLayoutEngine,
    paperRepository: TextCardPaperRepository,
    private val customCanvasStore: CustomCanvasStore,
    private val importService: TextCardImportService,
    projectStore: TextCardProjectStore,
    shareProvider: ImageShareProvider<Bitmap>,
    textCardService: DefaultTextCardService,
    backgroundHandoffBus: BackgroundHandoffBus,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _document = mutableStateOf(TextCardDocument())
    val document: TextCardDocument by _document

    private val _isEditing = mutableStateOf(false)
    val isEditing: Boolean by _isEditing

    private val _lastCustomCanvas = mutableStateOf<CanvasSpec.Custom?>(
        customCanvasStore.lastCustom()?.let { (width, height) -> CanvasSpec.Custom(width, height) }
    )
    val lastCustomCanvas: CanvasSpec.Custom? by _lastCustomCanvas

    private val _activePanel = mutableStateOf<EditorPanel?>(null)
    val activePanel: EditorPanel? by _activePanel

    private val _selectedRole = mutableStateOf<TextCardRole?>(null)
    val selectedRole: TextCardRole? by _selectedRole

    private val _pageSelection = mutableStateOf<TextCardSourceSelection?>(null)
    val pageSelection: TextCardSourceSelection? by _pageSelection

    private val _canvasTextEditSession = mutableStateOf<CanvasTextEditSession?>(null)
    internal val canvasTextEditSession: CanvasTextEditSession? by _canvasTextEditSession

    private val _contentResetVersion = mutableStateOf(0)
    val contentResetVersion: Int by _contentResetVersion

    private val _canUndo = mutableStateOf(false)
    val canUndo: Boolean by _canUndo
    private val _canRedo = mutableStateOf(false)
    val canRedo: Boolean by _canRedo

    private val _exportRequested = mutableStateOf(false)
    val exportRequested: Boolean by _exportRequested

    private var documentRevision by mutableStateOf(0L)
    private var contentEditSession = false
    private var contentSnapshotTaken = false
    private var canvasTextSnapshotTaken = false
    private var nextCanvasTextEditSessionId = 0L
    private var continuousEditActive = false
    private var continuousEditSnapshotTaken = false

    private val history = DocumentHistory<TextCardHistoryEntry> { it }

    private val layoutCoordinator = TextCardLayoutCoordinator(
        scope = componentScope,
        defaultDispatcher = defaultDispatcher,
        layoutEngine = layoutEngine,
        document = { document },
        documentRevision = { documentRevision },
        isCanvasTextEditing = { _canvasTextEditSession.value != null },
        pageSelection = { pageSelection },
        clearPageSelection = ::clearPageSelection,
        onBeforePageChange = {
            endContinuousEdit()
            endCanvasTextEdit(recompute = false)
        },
    )

    private val stationeryCoordinator = TextCardStationeryCoordinator(
        scope = componentScope,
        paperRepository = paperRepository,
        document = { document },
        prepareSwitch = {
            endContinuousEdit()
            endCanvasTextEdit()
        },
        mutateDocument = { recordHistory, transform -> mutateDocument(recordHistory, transform) },
    )

    private val projectCoordinator = TextCardProjectCoordinator(
        scope = componentScope,
        projectStore = projectStore,
        exportRenderer = exportRenderer,
        isEditing = { _isEditing.value },
        document = { document },
        documentRevision = { documentRevision },
        currentLayoutForRevision = { rev ->
            layoutCoordinator.layout?.takeIf { layoutCoordinator.completedLayoutRevision == rev }
        },
        onDurableDocumentSaved = { durable ->
            _document.value = durable
            registerSave()
        },
    )

    private val exportCoordinator = TextCardExportCoordinator(
        scope = componentScope,
        defaultDispatcher = defaultDispatcher,
        exportRenderer = exportRenderer,
        exportService = exportService,
        textCardService = textCardService,
        layoutEngine = layoutEngine,
        shareProvider = shareProvider,
        backgroundHandoffBus = backgroundHandoffBus,
        document = { document },
        layout = { layoutCoordinator.layout },
        currentPage = { layoutCoordinator.currentPage },
        requireDownloadedStationery = stationeryCoordinator::requireDownloadedStationery,
        onBackgroundFromHandoff = ::updateBackground,
        onNavigate = onNavigate,
        onRegisterSave = ::registerSave,
    )

    internal val annotationEditor = TextCardAnnotationEditor(
        document = { document },
        layout = { layoutCoordinator.layout },
        currentPage = { layoutCoordinator.currentPage },
        defaultText = { appContext.getString(R.string.textcard_new_block_content) },
        closeOtherEditing = {
            endContinuousEdit()
            endCanvasTextEdit()
            endTextEdit()
            _activePanel.value = null
            clearTextSelection()
        },
        snapshot = { history.snapshot(TextCardHistoryEntry(document, layoutCoordinator.currentAnchor)) },
        mutate = { recordHistory, transform -> mutateDocument(recordHistory, transform) },
        beginContinuous = { beginContinuousEdit() },
        endContinuous = { endContinuousEdit() },
    )

    val projects = projectCoordinator.projects
    val layout: TextCardLayout? get() = layoutCoordinator.layout
    val layoutError: String? get() = layoutCoordinator.layoutError
    val isLayoutComputing: Boolean get() = layoutCoordinator.isLayoutComputing
    val isLayoutCurrent: Boolean get() = layoutCoordinator.isLayoutCurrent
    val pageCountChange: Pair<Int, Int>? get() = layoutCoordinator.pageCountChange
    val currentPage: Int get() = layoutCoordinator.currentPage
    val longImageRequiredHeight: Int? get() = layoutCoordinator.longImageRequiredHeight

    val isProjectSaving: Boolean get() = projectCoordinator.isProjectSaving
    val lastSavedAt: Long? get() = projectCoordinator.lastSavedAt
    val projectSaveStatus: TextCardProjectSaveStatus get() = projectCoordinator.projectSaveStatus
    val isLoadingProject: Boolean get() = projectCoordinator.isLoadingProject

    val isSaving: Boolean get() = exportCoordinator.isSaving
    val isPreparingHandoff: Boolean get() = exportCoordinator.isPreparingHandoff

    val stationeryPapers: List<StationeryPaper> get() = stationeryCoordinator.stationeryPapers
    val downloadingStationeryIds: Set<String> get() = stationeryCoordinator.downloadingStationeryIds
    val stationeryRefreshing: Boolean get() = stationeryCoordinator.stationeryRefreshing

    val textBlocks: List<TextBlock> get() = document.textBlocks
    val background: BackgroundSpec get() = document.background
    val backgroundOpacity: Float get() = document.backgroundOpacity
    val hasSelectedTextBlock: Boolean
        get() = selectedRole != null || annotationEditor.selectedTextBlock != null
    val selectedTextBlockId: String?
        get() = annotationEditor.selectedTextBlock?.id ?: selectedRole?.let(document::block)?.id
    val editingTextBlockId: String?
        get() = selectedTextBlockId.takeIf { contentEditSession }

    init {
        projectCoordinator.refreshProjects()
        exportCoordinator.observeHandoff()
        startEditing(initialText)
        lifecycle.doOnStop {
            if (_isEditing.value) saveProject()
        }
    }

    override fun resetState() = Unit

    fun importBodyText(uri: String, onImported: () -> Unit) {
        if (projectCoordinator.isLoadingProject) return
        componentScope.launch {
            projectCoordinator.setLoading(true)
            runCatching { importService.readText(uri) }
                .onSuccess { text ->
                    val detectedMarkdown = looksLikeMarkdown(text)
                    mutateDocument { current ->
                        val updatedMode = if (detectedMarkdown) {
                            com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown
                        } else {
                            current.contentMode
                        }
                        current.copy(contentMode = updatedMode)
                            .updateBlock(TextCardRole.Body) {
                                it.copy(
                                    content = text,
                                    styleSpans = emptyList(),
                                    fontSpans = emptyList(),
                                )
                            }
                    }
                    onImported()
                }
                .onFailure(AppToastHost::showFailureToast)
            projectCoordinator.setLoading(false)
        }
    }

    fun updateCanvas(canvas: CanvasSpec) {
        if (document.canvas == canvas) return
        endContinuousEdit()
        endCanvasTextEdit()
        mutateDocument { it.copy(canvas = canvas) }
    }

    fun updateCustomCanvas(width: Int, height: Int) {
        val safeWidth = width.coerceIn(256, 4096)
        val safeHeight = height.coerceIn(256, 4096)
        val custom = CanvasSpec.Custom(safeWidth, safeHeight)
        customCanvasStore.saveLastCustom(safeWidth, safeHeight)
        _lastCustomCanvas.value = custom
        updateCanvas(custom)
    }

    fun startEditing(initialText: String) {
        endContinuousEdit()
        annotationEditor.reset()
        _canvasTextEditSession.value = null
        layoutCoordinator.reset()
        val trimmed = initialText.trim()
        val initialMode = if (looksLikeMarkdown(trimmed)) {
            com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown
        } else {
            com.wanbaohe.textcard.domain.model.TextCardContentMode.PlainText
        }
        val newDocument = TextCardDocument(contentMode = initialMode).updateBlock(TextCardRole.Body) {
            it.copy(content = trimmed)
        }
        projectCoordinator.startNewProject(newDocument.displayName())
        stationeryCoordinator.resetExplicitSelection()
        history.clear()
        refreshHistoryFlags()
        contentEditSession = false
        contentSnapshotTaken = false
        canvasTextSnapshotTaken = false
        _document.value = newDocument
        documentRevision++
        _exportRequested.value = false
        _selectedRole.value = null
        _pageSelection.value = null
        _activePanel.value = EditorPanel.Stationery
        _isEditing.value = true
        _contentResetVersion.update { it + 1 }
        registerChangesCleared()
        layoutCoordinator.recomputeLayout(immediate = true)
        projectCoordinator.scheduleAutosave()
        stationeryCoordinator.loadStationeryPapers()
    }

    fun openProject(id: String, openExport: Boolean = false) {
        projectCoordinator.openProject(
            id = id,
            onBeforeLoad = {
                endContinuousEdit()
                annotationEditor.reset()
                _canvasTextEditSession.value = null
                layoutCoordinator.reset()
            },
            onLoaded = { stored ->
                stationeryCoordinator.markExplicitlySelected()
                _document.value = stored.document
                documentRevision++
                projectCoordinator.markLoadedProject(
                    id = id,
                    name = stored.summary.name,
                    updatedAt = stored.summary.updatedAt,
                    revision = documentRevision,
                )
                _exportRequested.value = openExport
                _selectedRole.value = null
                _pageSelection.value = null
                _activePanel.value = null
                _isEditing.value = true
                _contentResetVersion.update { it + 1 }
                history.clear()
                refreshHistoryFlags()
                contentEditSession = false
                canvasTextSnapshotTaken = false
                registerChangesCleared()
                layoutCoordinator.recomputeLayout(immediate = true)
                stationeryCoordinator.loadStationeryPapers()
                stationeryCoordinator.ensureCurrentStationeryOriginal()
            },
        )
    }

    fun renameProject(id: String, name: String) = projectCoordinator.renameProject(id, name)
    fun duplicateProject(id: String) = projectCoordinator.duplicateProject(id)
    fun deleteProject(id: String) = projectCoordinator.deleteProject(id)
    var isClosing by mutableStateOf(false)
        private set
    var showExitSaveFailure by mutableStateOf(false)
        private set

    fun saveProject() {
        if (isClosing || showExitSaveFailure) return
        componentScope.launch { projectCoordinator.saveCurrentProject() }
    }

    fun consumeExportRequest() {
        _exportRequested.value = false
    }

    fun closeEditor() {
        if (!isEditing || isClosing || isLoadingProject || isSaving) return
        showExitSaveFailure = false
        endContinuousEdit()
        annotationEditor.finish()
        endCanvasTextEdit(recompute = false)
        contentEditSession = false
        _activePanel.value = null
        _selectedRole.value = null
        _pageSelection.value = null
        componentScope.launch {
            isClosing = true
            try {
                var saved = false
                for (attempt in 0 until 3) {
                    saved = projectCoordinator.saveCurrentProject()
                    if (saved || !isEditing || projectSaveStatus != TextCardProjectSaveStatus.Dirty) {
                        break
                    }
                }
                if (saved) {
                    leaveEditor()
                } else if (isEditing) {
                    showExitSaveFailure = projectSaveStatus == TextCardProjectSaveStatus.Failed
                }
            } finally {
                isClosing = false
            }
        }
    }

    fun continueEditing() {
        showExitSaveFailure = false
    }

    fun discardAfterSaveFailure() {
        if (!showExitSaveFailure || isClosing || !isEditing) return
        showExitSaveFailure = false
        leaveEditor()
    }

    private fun leaveEditor() {
        _isEditing.value = false
        onGoBack()
    }

    fun selectRole(role: TextCardRole) {
        if (canvasTextEditSession?.role != role) endCanvasTextEdit()
        layout?.pages?.getOrNull(currentPage)?.segments?.firstOrNull { it.role == role }?.let {
            layoutCoordinator.currentAnchor = TextCardSourceAnchor(role, it.sourceStart)
        }
        _selectedRole.value = role
        _pageSelection.value = null
    }

    fun clearTextSelection() {
        _selectedRole.value = null
        _pageSelection.value = null
    }

    fun selectTextBlock(id: String) {
        val role = TextCardRole.entries.firstOrNull { document.block(it).id == id } ?: return
        if (contentEditSession) beginTextEdit(id) else selectRole(role)
    }

    fun selectedTextBlock(): TextBlock? =
        annotationEditor.selectedTextBlock ?: selectedRole?.let(document::block)

    fun selectedFontTarget(): TextBlock? = selectedTextBlock()

    fun pageSelectionBlock(): TextBlock? = pageSelection?.let { selection ->
        canvasTextEditSession?.takeIf { it.role == selection.role }?.block
            ?: document.block(selection.role)
    }

    fun beginCanvasTextEdit(segment: TextCardSegment, pageIndex: Int, cursor: Int) {
        endCanvasTextEdit(recompute = false)
        layoutCoordinator.cancelPending()
        contentEditSession = false
        canvasTextSnapshotTaken = false
        val safeCursor = cursor.coerceIn(0, segment.block.content.length)
        layoutCoordinator.currentAnchor = TextCardSourceAnchor(
            role = segment.role,
            offset = segment.sourceStart + safeCursor,
        )
        _selectedRole.value = segment.role
        _pageSelection.value = null
        _activePanel.value = null
        layoutCoordinator.setCurrentPageDirect(pageIndex)
        _canvasTextEditSession.value = CanvasTextEditSession(
            id = ++nextCanvasTextEditSessionId,
            role = segment.role,
            pageIndex = pageIndex,
            sourceStart = segment.sourceStart,
            initialCursor = safeCursor,
            block = segment.block,
            previousText = segment.block.content,
        )
    }

    fun beginEmptyBodyEdit(pageIndex: Int = currentPage) {
        if (document.hasContent) return
        beginCanvasTextEdit(document.emptyBodySegment(), pageIndex, cursor = 0)
    }

    fun endCanvasTextEdit(recompute: Boolean = true) {
        val hadSession = _canvasTextEditSession.value != null
        _canvasTextEditSession.value = null
        _pageSelection.value = null
        canvasTextSnapshotTaken = false
        if (hadSession && recompute) layoutCoordinator.recomputeLayout(immediate = true)
    }

    fun updateCanvasTextSelection(sessionId: Long, start: Int, end: Int) {
        val session = _canvasTextEditSession.value?.takeIf { it.id == sessionId } ?: return
        val localStart = start.coerceIn(0, session.block.content.length)
        val localEnd = end.coerceIn(0, session.block.content.length)
        val from = minOf(localStart, localEnd)
        val to = maxOf(localStart, localEnd)
        layoutCoordinator.currentAnchor = TextCardSourceAnchor(
            role = session.role,
            offset = session.sourceStart + localStart,
        )
        _selectedRole.value = session.role
        _pageSelection.value = if (from < to) {
            TextCardSourceSelection(
                role = session.role,
                start = session.sourceStart + from,
                end = session.sourceStart + to,
            )
        } else null
    }

    fun clearPageSelection() {
        _pageSelection.value = null
    }

    fun syncCanvasTextEdit(
        sessionId: Long,
        content: String,
        spans: List<TextStyleSpan>,
    ) {
        val session = _canvasTextEditSession.value?.takeIf { it.id == sessionId } ?: return
        if (session.previousText == content && session.block.styleSpans == spans) return

        val textChanged = session.previousText != content
        val prefix = session.previousText.commonPrefixWith(content).length
        val suffixCapacity = minOf(session.previousText.length, content.length) - prefix
        val suffix = if (textChanged) {
            session.previousText.commonSuffixWith(content).length.coerceAtMost(suffixCapacity)
        } else 0
        val oldLocalEnd = session.previousText.length - suffix
        val newLocalEnd = content.length - suffix
        val replacement = content.substring(prefix, newLocalEnd)
        val updatedLocalBlock = if (textChanged) {
            session.block.replaceSourceText(
                start = prefix,
                end = oldLocalEnd,
                replacement = replacement,
                insertedStyles = emptyList(),
                insertedFonts = replacementFonts(session.block, prefix, oldLocalEnd, replacement.length),
            )
        } else session.block
        val styledLocalBlock = updatedLocalBlock.replaceSourceStyles(0, content.length, spans)
        val sourceEnd = session.sourceStart + content.length

        mutateDocument(recordHistory = !textChanged || !canvasTextSnapshotTaken) { current ->
            val previousColors = current.block(session.role).styleSpans.map { it.color }
            val result = current.updateBlock(session.role) { whole ->
                val updatedWhole = if (textChanged) {
                    val sourceChangeStart = session.sourceStart + prefix
                    val sourceChangeEnd = session.sourceStart + oldLocalEnd
                    whole.replaceSourceText(
                        start = sourceChangeStart,
                        end = sourceChangeEnd,
                        replacement = replacement,
                        insertedStyles = emptyList(),
                        insertedFonts = replacementFonts(
                            whole,
                            sourceChangeStart,
                            sourceChangeEnd,
                            replacement.length,
                        ),
                    )
                } else whole
                updatedWhole.replaceSourceStyles(
                    start = session.sourceStart,
                    end = sourceEnd,
                    inserted = spans.map { span ->
                        span.copy(
                            start = span.start + session.sourceStart,
                            end = span.end + session.sourceStart,
                        )
                    },
                )
            }
            val updatedColors = result.block(session.role).styleSpans.map { it.color }
            if (previousColors != updatedColors) result.copy(userCustomizedTextColor = true)
            else result
        }
        if (textChanged) canvasTextSnapshotTaken = true
        _canvasTextEditSession.value = session.copy(
            block = styledLocalBlock,
            previousText = content,
        )
    }

    private fun replacementFonts(
        block: TextBlock,
        start: Int,
        end: Int,
        replacementLength: Int,
    ): List<TextCardFontSpan> {
        if (replacementLength == 0) return emptyList()
        val override = if (start == end) {
            block.fontSpans.lastOrNull { start >= it.start && start < it.end }
        } else {
            block.fontSpans.lastOrNull { it.start < end && it.end > start }
        }
        return override?.let {
            listOf(TextCardFontSpan(start, start + replacementLength, it.font))
        }.orEmpty()
    }

    fun applyPageSelectionFont(font: FontType?) {
        val selection = _pageSelection.value ?: return
        mutateDocument { current ->
            current.updateBlock(selection.role) {
                it.replaceSourceFonts(
                    start = selection.start,
                    end = selection.end,
                    inserted = listOf(TextCardFontSpan(selection.start, selection.end, font)),
                )
            }
        }
        _canvasTextEditSession.update { session ->
            session?.takeIf { it.role == selection.role }?.let { active ->
                val start = selection.start - active.sourceStart
                val end = selection.end - active.sourceStart
                active.copy(
                    block = active.block.replaceSourceFonts(
                        start = start,
                        end = end,
                        inserted = listOf(TextCardFontSpan(start, end, font)),
                    )
                )
            }
        }
    }

    fun clearPageSelectionStyles() {
        val selection = _pageSelection.value ?: return
        mutateDocument { current ->
            current.updateBlock(selection.role) {
                it.clearSourceRangeStyles(selection.start, selection.end)
            }
        }
        _canvasTextEditSession.update { session ->
            session?.takeIf { it.role == selection.role }?.let { active ->
                active.copy(
                    block = active.block.clearSourceRangeStyles(
                        selection.start - active.sourceStart,
                        selection.end - active.sourceStart,
                    )
                )
            }
        }
    }

    fun beginTextEdit(id: String) {
        val role = TextCardRole.entries.firstOrNull { document.block(it).id == id } ?: return
        if (_canvasTextEditSession.value != null) endCanvasTextEdit()
        if (contentEditSession && selectedRole != role) endTextEdit()
        _selectedRole.value = role
        _pageSelection.value = null
        if (!contentEditSession) {
            contentEditSession = true
            contentSnapshotTaken = false
        }
    }

    fun updateContentTextSelection(role: TextCardRole, start: Int) {
        if (!contentEditSession || selectedRole != role) return
        layoutCoordinator.currentAnchor = TextCardSourceAnchor(
            role = role,
            offset = start.coerceIn(0, document.block(role).content.length),
        )
    }

    fun endTextEdit() {
        contentEditSession = false
    }

    fun syncEditingTextBlock(
        id: String,
        content: String,
        spans: List<TextStyleSpan>,
    ) {
        val role = TextCardRole.entries.firstOrNull { document.block(it).id == id } ?: return
        val current = document.block(role)
        if (current.content == content && current.styleSpans == spans) return
        if (!contentSnapshotTaken) {
            history.snapshot(TextCardHistoryEntry(document, layoutCoordinator.currentAnchor))
            contentSnapshotTaken = true
            refreshHistoryFlags()
        }
        mutateDocument(recordHistory = false) { document ->
            val result = document.updateBlock(role) { it.copy(content = content, styleSpans = spans) }
            val previousColors = current.styleSpans.map { it.color }
            val updatedColors = result.block(role).styleSpans.map { it.color }
            if (previousColors != updatedColors) result.copy(userCustomizedTextColor = true)
            else result
        }
    }

    fun updateTextBlock(id: String, transform: (TextBlock) -> TextBlock) {
        if (annotationEditor.updateTextBlock(id, transform)) return
        val role = TextCardRole.entries.firstOrNull { document.block(it).id == id } ?: return
        val previous = document.block(role)
        val updated = transform(previous)
        mutateDocument { current ->
            current.updateBlock(role) { updated }.let { result ->
                if (updated.color != previous.color ||
                    updated.styleSpans.map { it.color } != previous.styleSpans.map { it.color }
                ) result.copy(userCustomizedTextColor = true) else result
            }
        }
    }

    fun updateTextBlockTransform(id: String, transformed: TextBlock) {
        updateTextBlock(id) {
            it.copy(
                widthRatio = transformed.widthRatio.coerceIn(0.1f, 1f),
                widthManuallySet = transformed.widthManuallySet,
                offsetX = transformed.offsetX.coerceIn(-1f, 1f),
                offsetY = transformed.offsetY.coerceIn(-1f, 1f),
                scale = transformed.scale.coerceIn(0.1f, 10f),
                rotation = transformed.rotation,
            )
        }
    }

    fun applyFont(font: FontType?) {
        selectedTextBlockId?.let { id -> updateTextBlock(id) { it.copy(font = font) } }
    }

    fun beginContinuousEdit() {
        if (!continuousEditActive) {
            continuousEditActive = true
            continuousEditSnapshotTaken = false
        }
    }

    fun endContinuousEdit() {
        continuousEditActive = false
        continuousEditSnapshotTaken = false
    }

    fun updateBackground(spec: BackgroundSpec) {
        endContinuousEdit()
        stationeryCoordinator.markExplicitlySelected()
        mutateDocument { current ->
            val applyAutoInk = !current.userCustomizedTextColor
            val ink = spec.recommendedTextColor()
            val secondary = if (spec.isDarkSurface()) 0xFF9C978E else 0xFF666058
            current.copy(
                background = spec,
                canvas = if (spec !is BackgroundSpec.Stationery &&
                    current.canvas is CanvasSpec.Stationery
                ) CanvasSpec.Portrait else current.canvas,
                title = if (applyAutoInk) current.title.copy(color = ink) else current.title,
                body = if (applyAutoInk) current.body.copy(color = ink) else current.body,
                author = if (applyAutoInk) current.author.copy(color = secondary) else current.author,
                source = if (applyAutoInk) current.source.copy(color = secondary) else current.source,
            )
        }
    }

    fun applyArchetype(archetype: CardArchetype) {
        endContinuousEdit()
        endCanvasTextEdit()
        mutateDocument { current ->
            current.copy(
                templateId = archetype.id,
                title = current.title.copy(alignment = archetype.defaultAlignment),
                body = current.body.copy(
                    alignment = archetype.defaultAlignment,
                    lineSpacingMultiplier = archetype.defaultLineSpacing,
                    letterSpacingEm = archetype.defaultLetterSpacing,
                ),
            )
        }
    }

    fun applyEditorialPreset(preset: EditorialPreset) {
        endContinuousEdit()
        endCanvasTextEdit()
        stationeryCoordinator.markExplicitlySelected()
        mutateDocument { current ->
            current.copy(
                templateId = preset.archetype.id,
                background = preset.background,
                backgroundOpacity = 1f,
                userCustomizedTextColor = false,
                canvas = if (current.canvas is CanvasSpec.Stationery) {
                    CanvasSpec.Portrait
                } else current.canvas,
                title = current.title.copy(
                    color = preset.titleColor,
                    alignment = preset.archetype.defaultAlignment,
                ),
                body = current.body.copy(
                    color = preset.bodyColor,
                    alignment = preset.archetype.defaultAlignment,
                    lineSpacingMultiplier = preset.archetype.defaultLineSpacing,
                    letterSpacingEm = preset.archetype.defaultLetterSpacing,
                ),
                author = current.author.copy(color = preset.secondaryColor),
                source = current.source.copy(color = preset.secondaryColor),
            )
        }
    }

    fun resetCurrentCard() {
        endContinuousEdit()
        endCanvasTextEdit(recompute = false)
        endTextEdit()
        annotationEditor.reset()
        stationeryCoordinator.resetExplicitSelection()
        mutateDocument {
            TextCardDocument(
                exportFormat = it.exportFormat,
                exportQuality = it.exportQuality,
            )
        }
        _selectedRole.value = null
        _pageSelection.value = null
        _contentResetVersion.update { it + 1 }
    }

    fun followSelectedStationery() {
        val stationery = document.background as? BackgroundSpec.Stationery ?: return
        updateCanvas(
            CanvasSpec.Stationery(
                paperId = stationery.paperId,
                stationeryWidth = stationery.nativeWidth,
                stationeryHeight = stationery.nativeHeight,
            )
        )
    }

    fun updateBackgroundOpacity(opacity: Float) {
        beginContinuousEdit()
        mutateDocument { it.copy(backgroundOpacity = opacity.coerceIn(0f, 1f)) }
    }

    fun updateBackgroundImageOffset(dx: Float, dy: Float) {
        val image = document.background as? BackgroundSpec.Image ?: return
        beginContinuousEdit()
        mutateDocument { current ->
            current.copy(
                background = image.copy(
                    offsetX = (image.offsetX + dx).coerceIn(
                        -CardLayout.BACKGROUND_IMAGE_MAX_OFFSET,
                        CardLayout.BACKGROUND_IMAGE_MAX_OFFSET,
                    ),
                    offsetY = (image.offsetY + dy).coerceIn(
                        -CardLayout.BACKGROUND_IMAGE_MAX_OFFSET,
                        CardLayout.BACKGROUND_IMAGE_MAX_OFFSET,
                    ),
                )
            )
        }
    }

    fun updateOutputMode(mode: TextCardOutputMode) {
        endContinuousEdit()
        endCanvasTextEdit()
        mutateDocument { it.copy(outputMode = mode) }
    }

    fun updateContentMode(mode: com.wanbaohe.textcard.domain.model.TextCardContentMode) {
        if (document.contentMode == mode) return
        endContinuousEdit()
        endCanvasTextEdit(recompute = false)
        endTextEdit()
        mutateDocument { it.copy(contentMode = mode) }
    }

    fun updateMarkdownBody(markdown: String) {
        if (document.body.content == markdown && document.isMarkdownMode) return
        endContinuousEdit()
        endCanvasTextEdit(recompute = false)
        endTextEdit()
        mutateDocument { current ->
            current.copy(
                contentMode = com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown,
            ).updateBlock(TextCardRole.Body) { block ->
                block.copy(
                    content = markdown,
                    styleSpans = emptyList(),
                    fontSpans = emptyList(),
                )
            }
        }
        _contentResetVersion.update { it + 1 }
    }

    fun updateShowPageNumber(show: Boolean) {
        mutateDocument { it.copy(showPageNumber = show) }
    }

    fun updateExportSettings(
        format: TextCardExportFormat = document.exportFormat,
        quality: Int = document.exportQuality,
    ) {
        mutateDocument(recordHistory = false) {
            it.copy(
                exportFormat = format,
                exportQuality = quality.coerceIn(10, 100),
            )
        }
    }

    fun setCurrentPage(index: Int, preservePageSelection: Boolean = false) =
        layoutCoordinator.setCurrentPage(index, preservePageSelection)

    fun previewState(): TextCardRenderState? = layoutCoordinator.previewState()

    fun togglePanel(panel: EditorPanel) {
        _activePanel.update { if (it == panel) null else panel }
    }

    fun setActivePanel(panel: EditorPanel?) {
        if (panel != null && annotationEditor.isActive) {
            annotationEditor.finish()
        }
        _activePanel.value = panel
    }

    fun undo() {
        endContinuousEdit()
        endCanvasTextEdit(recompute = false)
        endTextEdit()
        annotationEditor.endTextEdit()
        val restored = history.undo(TextCardHistoryEntry(document, layoutCoordinator.currentAnchor))
            ?: return
        applyHistory(restored)
    }

    fun redo() {
        endContinuousEdit()
        endCanvasTextEdit(recompute = false)
        endTextEdit()
        annotationEditor.endTextEdit()
        val restored = history.redo(TextCardHistoryEntry(document, layoutCoordinator.currentAnchor))
            ?: return
        applyHistory(restored)
    }

    private fun applyHistory(restored: TextCardHistoryEntry) {
        _document.value = restored.document.copy(
            exportFormat = document.exportFormat,
            exportQuality = document.exportQuality,
        )
        layoutCoordinator.currentAnchor = document.normalizedAnchor(restored.anchor)
        _pageSelection.value = null
        _contentResetVersion.update { it + 1 }
        documentRevision++
        refreshHistoryFlags()
        registerChanges()
        layoutCoordinator.recomputeLayout(immediate = true)
        projectCoordinator.scheduleAutosave()
    }

    private fun mutateDocument(
        recordHistory: Boolean = true,
        transform: (TextCardDocument) -> TextCardDocument,
    ) {
        val updated = transform(document)
        if (updated == document) return
        val shouldSnapshot = when {
            !recordHistory -> false
            continuousEditActive -> !continuousEditSnapshotTaken
            else -> true
        }
        if (shouldSnapshot) {
            history.snapshot(TextCardHistoryEntry(document, layoutCoordinator.currentAnchor))
            if (continuousEditActive) continuousEditSnapshotTaken = true
        }
        _document.value = updated
        documentRevision++
        refreshHistoryFlags()
        registerChanges()
        if (_canvasTextEditSession.value == null) layoutCoordinator.recomputeLayout()
        projectCoordinator.scheduleAutosave()
    }

    private fun refreshHistoryFlags() {
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    fun saveCard(currentPageOnly: Boolean = false) = exportCoordinator.saveCard(currentPageOnly)
    fun shareCard(currentPageOnly: Boolean = false) = exportCoordinator.shareCard(currentPageOnly)
    fun cancelSaving() = exportCoordinator.cancelSaving()
    fun startBackgroundHandoff() = exportCoordinator.startBackgroundHandoff()
    suspend fun renderExportEstimate(): Bitmap? = exportCoordinator.renderExportEstimate()

    fun selectStationery(paper: StationeryPaper, notifyOnFailure: Boolean = true) =
        stationeryCoordinator.selectStationery(paper, notifyOnFailure)

    fun loadStationeryPapers() = stationeryCoordinator.loadStationeryPapers()
    fun refreshStationeryPapers() = stationeryCoordinator.refreshStationeryPapers()

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialText: String,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): TextCardComponent
    }
}

private val MarkdownHeadingRegex = Regex("""(?m)^\s*#{1,6}\s+\S""")
private val MarkdownTableRegex = Regex("""(?m)^\|.+\|\s*\n\|[\s:|-]+\|""")

/**
 * 识别从 AI 聊天等入口传入的初始文本是否带有明显 Markdown 特征（代码块、公式、标题、表格），
 * 命中后默认进入 Markdown 排版模式，避免普通纯文本语录误触发。
 */
private fun looksLikeMarkdown(text: String): Boolean {
    if (text.isBlank()) return false
    return text.contains("```") ||
        text.contains("$$") ||
        MarkdownHeadingRegex.containsMatchIn(text) ||
        MarkdownTableRegex.containsMatchIn(text)
}
