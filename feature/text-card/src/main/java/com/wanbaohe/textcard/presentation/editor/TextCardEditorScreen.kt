@file:OptIn(ExperimentalFoundationApi::class)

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

package com.wanbaohe.textcard.presentation.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.text.clearSelectionStyles
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.theme.AppWidthMode
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRedo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiFont
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EditorPreviewBlurScope
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.glassDense
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardAnnotationType
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRole
import com.wanbaohe.textcard.domain.model.TextCardSegment
import com.wanbaohe.textcard.domain.model.toTextStyleSpan
import com.wanbaohe.textcard.presentation.editor.panels.ContentPanel
import com.wanbaohe.textcard.presentation.editor.panels.PageSelectionPanel
import com.wanbaohe.textcard.presentation.editor.panels.PagesPanel
import com.wanbaohe.textcard.presentation.editor.panels.StationeryPanel
import com.wanbaohe.textcard.presentation.editor.panels.TextStyleTabBody
import com.wanbaohe.textcard.presentation.screenLogic.EditorPanel
import com.wanbaohe.textcard.presentation.screenLogic.TextCardAnnotationPanel
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import com.wanbaohe.textcard.presentation.screenLogic.TextCardProjectSaveStatus
import kotlinx.coroutines.flow.drop

@Composable
fun TextCardEditorScreen(component: TextCardComponent) {
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showRecentProjects by rememberSaveable { mutableStateOf(false) }
    var showMarkdownEditor by rememberSaveable { mutableStateOf(false) }
    var textPanelInitialPage by rememberSaveable { mutableIntStateOf(0) }
    var textPanelVersion by rememberSaveable { mutableIntStateOf(0) }
    val projects by component.projects.collectAsState()
    LaunchedEffect(component.exportRequested) {
        if (component.exportRequested) {
            showExportSheet = true
            component.consumeExportRequest()
        }
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val fieldStates = remember(component.contentResetVersion) {
        TextCardRole.entries.associateWith { role ->
            val block = component.document.block(role)
            TextFieldState(block.content, TextRange(block.content.length)).also { state ->
                block.styleSpans.forEach { span ->
                    span.clamped(block.content.length)?.let { clamped ->
                        state.edit { addStyle(clamped.toSpanStyle(), clamped.start, clamped.end) }
                    }
                }
            }
        }
    }
    val syncRole: (TextCardRole) -> Unit = { role ->
        val state = fieldStates.getValue(role)
        component.syncEditingTextBlock(
            id = component.document.block(role).id,
            content = state.text.toString(),
            spans = state.modelStyles()
        )
    }
    val canvasSession = component.canvasTextEditSession
    val canvasFontFamilies = canvasSession?.block?.fontSpans?.map {
        it.font.toUiFont().fontFamily
    }
    val canvasFieldState = remember(canvasSession?.id) {
        canvasSession?.let { session ->
            TextFieldState(
                initialText = session.block.content,
                initialSelection = TextRange(session.initialCursor)
            ).also { state ->
                session.block.styleSpans.forEach { span ->
                    span.clamped(session.block.content.length)?.let { clamped ->
                        state.edit { addStyle(clamped.toSpanStyle(), clamped.start, clamped.end) }
                    }
                }
                session.block.fontSpans.forEachIndexed { index, span ->
                    span.clamped(session.block.content.length)?.let { clamped ->
                        state.edit {
                            addStyle(
                                SpanStyle(fontFamily = canvasFontFamilies?.get(index)),
                                clamped.start,
                                clamped.end
                            )
                        }
                    }
                }
            }
        }
    }
    val syncCanvasState = {
        val session = component.canvasTextEditSession
        val state = canvasFieldState
        if (session != null && state != null) {
            component.syncCanvasTextEdit(
                sessionId = session.id,
                content = state.text.toString(),
                spans = state.modelStyles()
            )
        }
    }
    val annotationBlock = component.annotationEditor.textEditId?.let { id ->
        component.document.annotations.firstOrNull { it.id == id }
            ?.let { (it.type as? TextCardAnnotationType.Text)?.block }
    }
    val annotationFontFamilies = annotationBlock?.fontSpans?.map { it.font.toUiFont().fontFamily }
    val annotationFieldState = remember(component.annotationEditor.textEditId) {
        annotationBlock?.let { block ->
            TextFieldState(block.content, TextRange(block.content.length)).also { state ->
                block.styleSpans.forEach { span ->
                    span.clamped(block.content.length)?.let { clamped ->
                        state.edit { addStyle(clamped.toSpanStyle(), clamped.start, clamped.end) }
                    }
                }
                block.fontSpans.forEachIndexed { index, span ->
                    span.clamped(block.content.length)?.let { clamped ->
                        state.edit {
                            addStyle(
                                SpanStyle(fontFamily = annotationFontFamilies?.get(index)),
                                clamped.start,
                                clamped.end
                            )
                        }
                    }
                }
            }
        }
    }
    val syncAnnotationState = {
        val id = component.annotationEditor.textEditId
        val state = annotationFieldState
        if (id != null && state != null) {
            component.annotationEditor.syncTextEdit(
                id = id,
                content = state.text.toString(),
                spans = state.modelStyles()
            )
        }
    }
    val refreshContentRole: (TextCardRole) -> Unit = { role ->
        val block = component.document.block(role)
        val state = fieldStates.getValue(role)
        val previousSelection = state.selection
        state.replaceWith(block, previousSelection)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            component.importBodyText(it.toString()) { refreshContentRole(TextCardRole.Body) }
        }
    }
    val finishCanvasEditing = {
        val role = component.canvasTextEditSession?.role
        syncCanvasState()
        syncAnnotationState()
        component.annotationEditor.endTextEdit()
        component.endCanvasTextEdit()
        if (role != null) refreshContentRole(role)
    }
    val onSegmentTap: (TextCardSegment, Int, Int) -> Unit = { segment, pageIndex, cursor ->
        if (component.canvasTextEditSession != null) finishCanvasEditing()
        if (!component.document.hasContent && segment.role == TextCardRole.Body) {
            component.beginCanvasTextEdit(segment, pageIndex, cursor)
        } else if (component.selectedRole == segment.role) {
            component.beginCanvasTextEdit(segment, pageIndex, cursor)
        } else {
            component.selectRole(segment.role)
        }
    }
    val onSegmentEdit: (TextCardSegment, Int, Int) -> Unit = { segment, pageIndex, cursor ->
        if (component.canvasTextEditSession != null) finishCanvasEditing()
        component.beginCanvasTextEdit(segment, pageIndex, cursor)
    }
    val immersiveModeState = rememberImmersiveModeState()
    val onCanvasTap = {
        if (!component.document.hasContent && component.canvasTextEditSession == null) {
            if (immersiveModeState.isImmersive) {
                immersiveModeState.exitImmersive()
            } else if (component.document.isMarkdownMode) {
                showMarkdownEditor = true
            } else {
                component.beginEmptyBodyEdit()
            }
        } else if (
            component.canvasTextEditSession != null ||
            component.editingTextBlockId != null ||
            component.selectedRole != null ||
            component.activePanel != null ||
            component.annotationEditor.selectedId != null
        ) {
            finishCanvasEditing()
            component.endTextEdit()
            component.clearTextSelection()
            component.setActivePanel(null)
            component.annotationEditor.select(null)
            focusManager.clearFocus()
            keyboardController?.hide()
        } else if (!component.annotationEditor.isActive) {
            // 面板已收起且无选中态时，单击画布切换纯净画廊沉浸态
            immersiveModeState.toggle()
        }
        Unit
    }
    val onTextEditCommit = {
        finishCanvasEditing()
        focusManager.clearFocus()
        keyboardController?.hide()
        Unit
    }
    val onOpenStylePanel = {
        if (component.annotationEditor.isActive && component.annotationEditor.selectedTextBlock != null) {
            component.annotationEditor.openTextStylePanel()
        } else {
            if (component.selectedRole == null) component.selectRole(TextCardRole.Body)
            textPanelInitialPage = 1
            textPanelVersion++
            component.setActivePanel(EditorPanel.Content)
        }
        focusManager.clearFocus()
        keyboardController?.hide()
        Unit
    }
    val onClearSelectionStyles = {
        val annotationState = annotationFieldState
        val state = canvasFieldState
        if (annotationState != null) {
            component.beginContinuousEdit()
            annotationState.clearSelectionStyles(onChanged = syncAnnotationState)
            component.endContinuousEdit()
        } else if (state != null) {
            component.beginContinuousEdit()
            state.clearSelectionStyles(onChanged = syncCanvasState)
            component.clearPageSelectionStyles()
            component.endContinuousEdit()
        }
    }

    LaunchedEffect(canvasFieldState, canvasSession?.id) {
        val state = canvasFieldState ?: return@LaunchedEffect
        snapshotFlow { state.text.toString() to state.modelStyles() }
            .drop(1)
            .collect { syncCanvasState() }
    }
    LaunchedEffect(canvasFieldState, canvasSession?.id) {
        val state = canvasFieldState ?: return@LaunchedEffect
        val sessionId = canvasSession?.id ?: return@LaunchedEffect
        snapshotFlow { state.selection }.collect { selection ->
            component.updateCanvasTextSelection(
                sessionId = sessionId,
                start = selection.start,
                end = selection.end
            )
        }
    }
    LaunchedEffect(annotationFieldState, component.annotationEditor.textEditId) {
        val state = annotationFieldState ?: return@LaunchedEffect
        snapshotFlow { state.text.toString() to state.modelStyles() }
            .drop(1)
            .collect { syncAnnotationState() }
    }
    fieldStates.forEach { (role, state) ->
        LaunchedEffect(state) {
            snapshotFlow { state.text.toString() to state.modelStyles() }
                .drop(1)
                .collect { syncRole(role) }
        }
        LaunchedEffect(state) {
            snapshotFlow { state.selection }.collect { selection ->
                component.updateContentTextSelection(role, selection.start)
            }
        }
    }

    val closePanel = {
        component.endContinuousEdit()
        component.setActivePanel(null)
        if (component.canvasTextEditSession == null) {
            component.endTextEdit()
            component.clearPageSelection()
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    val openPanel: (EditorPanel) -> Unit = { panel ->
        if (component.activePanel == panel) {
            closePanel()
        } else {
            component.endContinuousEdit()
            focusManager.clearFocus()
            keyboardController?.hide()
            if (panel == EditorPanel.Content) {
                if (component.selectedRole == null) component.selectRole(TextCardRole.Body)
                textPanelInitialPage = 0
                textPanelVersion++
            } else {
                finishCanvasEditing()
                component.endTextEdit()
                component.clearPageSelection()
            }
            component.setActivePanel(panel)
        }
    }

    var moreMenuExpanded by remember { mutableStateOf(false) }
    var undoRedoBarExpanded by rememberSaveable { mutableStateOf(true) }
    val widthMode = AppTheme.uiProfile.widthMode
    val isWideStudio = widthMode == AppWidthMode.Medium || widthMode == AppWidthMode.Expanded
    EditorPreviewBlurScope {
    Box(modifier = Modifier.fillMaxSize()) {
    BaseScreen(
        modifier = Modifier.fillMaxSize().imePadding(),
        title = {
            Text(stringResource(R.string.textcard_title))
        },
        onGoBack = {
            finishCanvasEditing()
            component.closeEditor()
        },
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        ),
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        isBackHandler = !showMarkdownEditor &&
            !immersiveModeState.isImmersive &&
            component.canvasTextEditSession == null &&
            component.editingTextBlockId == null &&
            component.activePanel == null &&
            !component.annotationEditor.isActive,
        actions = {
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.textcard_more_actions),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                ) {
                    if (projects.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_recent_projects)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                showRecentProjects = true
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (component.projectSaveStatus == TextCardProjectSaveStatus.Failed) {
                                        R.string.textcard_save_failed_retry
                                    } else {
                                        R.string.textcard_save_now
                                    }
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSave,
                                contentDescription = null,
                            )
                        },
                        enabled = component.projectSaveStatus != TextCardProjectSaveStatus.Saving,
                        onClick = {
                            moreMenuExpanded = false
                            finishCanvasEditing()
                            component.saveProject()
                        },
                    )
                    if (component.document.hasContent) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_share_images)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                finishCanvasEditing()
                                component.shareCard()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_backup_source)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                val source = component.document.textBlocks
                                    .map { it.content }
                                    .filter { it.isNotBlank() }
                                    .joinToString("\n\n")
                                clipboard.setText(AnnotatedString(source))
                                AppToastHost.showToast(R.string.textcard_source_copied)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.textcard_reset_card)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFormatClear,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                component.resetCurrentCard()
                            },
                        )
                    }
                }
            }
        },
        content = {
            BackHandler(
                enabled = immersiveModeState.isImmersive ||
                    component.canvasTextEditSession != null ||
                    component.editingTextBlockId != null ||
                    component.activePanel != null ||
                    component.annotationEditor.isActive
            ) {
                when {
                    immersiveModeState.isImmersive -> immersiveModeState.exitImmersive()
                    component.annotationEditor.panel != null -> component.annotationEditor.dismissPanel()
                    component.annotationEditor.textEditId != null -> onTextEditCommit()
                    component.annotationEditor.drawSession != null -> component.annotationEditor.cancelDrawing()
                    component.annotationEditor.isActive -> component.annotationEditor.finish()
                    component.activePanel != null -> closePanel()
                    component.canvasTextEditSession != null -> onTextEditCommit()
                    else -> {
                        component.endTextEdit()
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                }
            }
            val stageContent: @Composable (Modifier) -> Unit = { stageModifier ->
            BoxWithConstraints(
                modifier = stageModifier
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                val pages = component.layout?.pages.orEmpty()
                when {
                    component.document.outputMode == TextCardOutputMode.LongImage &&
                        component.document.requiresStitchedLongImage -> {
                        if (pages.isEmpty()) {
                            LayoutStatus(component)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                pages.forEachIndexed { index, page ->
                                    CardCanvasPreview(
                                        state = page,
                                        liveDocument = component.document,
                                        selectedRole = component.selectedRole,
                                        editingSession = canvasSession,
                                        editingState = canvasFieldState,
                                        annotationEditor = component.annotationEditor,
                                        annotationEditingState = annotationFieldState,
                                        annotationDrawSession = component.annotationEditor.drawSession.takeIf {
                                            component.currentPage == index
                                        },
                                        onAnnotationEditingSync = syncAnnotationState,
                                        pageIndex = index,
                                        onSegmentTap = { segment, cursor ->
                                            onSegmentTap(segment, index, cursor)
                                        },
                                        onSegmentEdit = { segment, cursor ->
                                            onSegmentEdit(segment, index, cursor)
                                        },
                                        onMarkdownEdit = { showMarkdownEditor = true },
                                        onSegmentTransform = { segment, transformed ->
                                            component.updateTextBlockTransform(
                                                component.document.block(segment.role).id,
                                                transformed
                                            )
                                        },
                                        onGestureStart = component::beginContinuousEdit,
                                        onGestureEnd = component::endContinuousEdit,
                                        onCanvasTap = onCanvasTap,
                                        onBackgroundDrag = component::updateBackgroundImageOffset,
                                        onEditingSync = syncCanvasState,
                                        onOpenStylePanel = onOpenStylePanel,
                                        onClearSelectionStyles = onClearSelectionStyles,
                                        selectionToolbarVisible = component.activePanel != EditorPanel.Content &&
                                            component.annotationEditor.panel != TextCardAnnotationPanel.TextStyle,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                    component.document.outputMode == TextCardOutputMode.LongImage -> {
                        val state = component.previewState()
                        if (state == null) {
                            LayoutStatus(component)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                CardCanvasPreview(
                                    state = state,
                                    liveDocument = component.document,
                                    selectedRole = component.selectedRole,
                                    editingSession = canvasSession,
                                    editingState = canvasFieldState,
                                    annotationEditor = component.annotationEditor,
                                    annotationEditingState = annotationFieldState,
                                    annotationDrawSession = component.annotationEditor.drawSession,
                                    onAnnotationEditingSync = syncAnnotationState,
                                    pageIndex = component.currentPage,
                                    onSegmentTap = { segment, cursor ->
                                        onSegmentTap(segment, component.currentPage, cursor)
                                    },
                                    onSegmentEdit = { segment, cursor ->
                                        onSegmentEdit(segment, component.currentPage, cursor)
                                    },
                                    onMarkdownEdit = { showMarkdownEditor = true },
                                    onSegmentTransform = { segment, transformed ->
                                        component.updateTextBlockTransform(
                                            component.document.block(segment.role).id,
                                            transformed
                                        )
                                    },
                                    onGestureStart = component::beginContinuousEdit,
                                    onGestureEnd = component::endContinuousEdit,
                                    onCanvasTap = onCanvasTap,
                                    onBackgroundDrag = component::updateBackgroundImageOffset,
                                    onEditingSync = syncCanvasState,
                                    onOpenStylePanel = onOpenStylePanel,
                                    onClearSelectionStyles = onClearSelectionStyles,
                                    selectionToolbarVisible = component.activePanel != EditorPanel.Content &&
                                        component.annotationEditor.panel != TextCardAnnotationPanel.TextStyle,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    pages.isEmpty() -> LayoutStatus(component)
                    else -> {
                        val pagerState = rememberPagerState(
                            initialPage = component.currentPage.coerceIn(0, pages.size - 1),
                            pageCount = { pages.size }
                        )
                        LaunchedEffect(pagerState.currentPage) {
                            component.setCurrentPage(pagerState.currentPage)
                        }
                        LaunchedEffect(component.currentPage, pages.size) {
                            if (pagerState.currentPage != component.currentPage) {
                                pagerState.scrollToPage(component.currentPage)
                            }
                        }
                        val previewMaxHeight = maxHeight - if (pages.size > 1) 28.dp else 0.dp
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = canvasSession == null &&
                                    !component.annotationEditor.isActive,
                                modifier = Modifier.fillMaxWidth()
                            ) { index ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CardCanvasPreview(
                                        state = pages[index],
                                        liveDocument = component.document,
                                        selectedRole = component.selectedRole,
                                        editingSession = canvasSession,
                                        editingState = canvasFieldState,
                                        annotationEditor = component.annotationEditor,
                                        annotationEditingState = annotationFieldState,
                                        annotationDrawSession = component.annotationEditor.drawSession.takeIf {
                                            component.currentPage == index
                                        },
                                        onAnnotationEditingSync = syncAnnotationState,
                                        pageIndex = index,
                                        onSegmentTap = { segment, cursor ->
                                            onSegmentTap(segment, index, cursor)
                                        },
                                        onSegmentEdit = { segment, cursor ->
                                            onSegmentEdit(segment, index, cursor)
                                        },
                                        onMarkdownEdit = { showMarkdownEditor = true },
                                        onSegmentTransform = { segment, transformed ->
                                            component.updateTextBlockTransform(
                                                component.document.block(segment.role).id,
                                                transformed
                                            )
                                        },
                                        onGestureStart = component::beginContinuousEdit,
                                        onGestureEnd = component::endContinuousEdit,
                                        onCanvasTap = onCanvasTap,
                                        onBackgroundDrag = component::updateBackgroundImageOffset,
                                        onEditingSync = syncCanvasState,
                                        onOpenStylePanel = onOpenStylePanel,
                                        onClearSelectionStyles = onClearSelectionStyles,
                                        selectionToolbarVisible = component.activePanel != EditorPanel.Content &&
                                            component.annotationEditor.panel != TextCardAnnotationPanel.TextStyle,
                                        modifier = Modifier.heightIn(max = previewMaxHeight)
                                    )
                                }
                            }
                            if (pages.size > 1) {
                                Text(
                                    text = stringResource(
                                        R.string.textcard_page_indicator,
                                        pagerState.currentPage + 1,
                                        pages.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            if (component.isLayoutComputing) {
                                Text(
                                    text = stringResource(R.string.textcard_layout_updating),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            component.pageCountChange?.let { (before, after) ->
                                Text(
                                    text = stringResource(
                                        R.string.textcard_page_count_transition,
                                        before,
                                        after
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (component.annotationEditor.isActive) {
                    AnnotationToolRail(
                        editor = component.annotationEditor,
                        containerHeightPx = constraints.maxHeight.toFloat(),
                    )
                }
                val showUndoBar = !immersiveModeState.isImmersive && (
                    component.canUndo ||
                        component.canRedo ||
                        component.annotationEditor.drawSession != null
                    )
                if (showUndoBar) {
                    CollapsibleFloatingBar(
                        expanded = undoRedoBarExpanded,
                        onExpandedChange = { undoRedoBarExpanded = it },
                        expandContentDescription = stringResource(R.string.textcard_undo),
                        collapseContentDescription = stringResource(R.string.textcard_hide_options),
                        modifier = Modifier
                            .align(Alignment.TopStart),
                    ) {
                        EnhancedIconButton(
                            onClick = {
                                val drawSession = component.annotationEditor.drawSession
                                if (drawSession != null) {
                                    drawSession.undo()
                                } else {
                                    syncCanvasState()
                                    component.undo()
                                }
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            enabled = component.annotationEditor.drawSession?.canUndo ?: component.canUndo,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUndo,
                                contentDescription = stringResource(R.string.textcard_undo),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        EnhancedIconButton(
                            onClick = {
                                val drawSession = component.annotationEditor.drawSession
                                if (drawSession != null) {
                                    drawSession.redo()
                                } else {
                                    syncCanvasState()
                                    component.redo()
                                }
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            enabled = component.annotationEditor.drawSession?.canRedo ?: component.canRedo,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRedo,
                                contentDescription = stringResource(R.string.textcard_redo),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            }

            val chromeContent: @Composable () -> Unit = {
            if (component.annotationEditor.isActive) {
                AnnotationBottomBar(
                    component = component,
                    onDoneText = onTextEditCommit,
                )
            } else {
                EditorBottomBar(
                    component = component,
                    isCanvasEditing = canvasSession != null && component.activePanel == null,
                    onDoneEditing = onTextEditCommit,
                    onPanelClick = openPanel,
                    onExportClick = {
                        finishCanvasEditing()
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        showExportSheet = true
                    },
                    panelContent = { panel ->
                        when (panel) {
                            EditorPanel.Stationery -> StationeryPanel(component)
                            EditorPanel.Content -> {
                                val state = canvasFieldState
                                if (state != null && component.pageSelection != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState()),
                                    ) {
                                        PageSelectionPanel(
                                            component = component,
                                            state = state,
                                            onStylesChanged = syncCanvasState,
                                        )
                                    }
                                } else {
                                    val contentLabel = stringResource(R.string.textcard_tab_content)
                                    val styleLabel = stringResource(R.string.textcard_tab_style)
                                    val typographyLabel = stringResource(R.string.textcard_tab_typography)
                                    val effectsLabel = stringResource(R.string.textcard_tab_effects)
                                    // 单层扁平 4 Tab，彻底消除旧版「内容/文字设置 → 样式/页面/特效」三层套娃
                                    val tabs = remember(contentLabel, styleLabel, typographyLabel, effectsLabel) {
                                        listOf(
                                            EditorPanelTab(id = "content", label = contentLabel),
                                            EditorPanelTab(id = "style", label = styleLabel),
                                            EditorPanelTab(id = "typography", label = typographyLabel),
                                            EditorPanelTab(id = "effects", label = effectsLabel),
                                        )
                                    }
                                    val role = component.selectedRole
                                    val activeEditingState = if (
                                        component.editingTextBlockId != null && role != null
                                    ) fieldStates.getValue(role) else null
                                    val applyWholeBlockSync = {
                                        if (role != null) {
                                            val field = fieldStates.getValue(role)
                                            val spans = component.document.block(role).styleSpans
                                            field.edit {
                                                getSpanStyles(
                                                    TextRange(0, field.text.length)
                                                ).forEach { removeStyle(it) }
                                                spans.forEach { span ->
                                                    span.clamped(field.text.length)?.let {
                                                        addStyle(
                                                            it.toSpanStyle(),
                                                            it.start,
                                                            it.end,
                                                        )
                                                    }
                                                }
                                            }
                                            syncRole(role)
                                        }
                                    }
                                    key(textPanelVersion) {
                                        EditorPagedPanel(
                                            tabs = tabs,
                                            initialPage = textPanelInitialPage,
                                            pageHeight = null,
                                            userScrollEnabled = false,
                                        ) { page ->
                                            if (page == 0) {
                                                ContentPanel(
                                                    states = fieldStates,
                                                    selectedRole = component.selectedRole ?: TextCardRole.Body,
                                                    onSelectRole = { selected ->
                                                        component.selectRole(selected)
                                                    },
                                                    contentMode = component.document.contentMode,
                                                    onContentModeChange = component::updateContentMode,
                                                    onOpenMarkdownEditor = { showMarkdownEditor = true },
                                                    onFocusRole = { focused ->
                                                        component.beginTextEdit(
                                                            component.document.block(focused).id
                                                        )
                                                    },
                                                    onPaste = { target ->
                                                        clipboard.getText()?.text?.let { pasted ->
                                                            val targetState = fieldStates.getValue(target)
                                                            targetState.edit { replace(0, length, pasted) }
                                                            component.beginTextEdit(
                                                                component.document.block(target).id
                                                            )
                                                        }
                                                    },
                                                    onImport = {
                                                        importLauncher.launch(
                                                            arrayOf(
                                                                "text/plain",
                                                                "text/markdown",
                                                                "text/x-markdown",
                                                            )
                                                        )
                                                    },
                                                )
                                            } else {
                                                TextStyleTabBody(
                                                    page = page - 1,
                                                    component = component,
                                                    editingState = activeEditingState,
                                                    editingBlock = component.selectedTextBlock(),
                                                    onEditingSync = {
                                                        if (role != null) syncRole(role)
                                                    },
                                                    onWholeBlockStyleApplied = applyWholeBlockSync,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            EditorPanel.Layout -> PagesPanel(component = component)
                            EditorPanel.Annotation -> Unit
                        }
                    },
                )
            }
            }

            if (isWideStudio && !immersiveModeState.isImmersive) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    stageContent(Modifier.weight(1f).fillMaxHeight())
                    Box(
                        modifier = Modifier
                            .width(360.dp)
                            .fillMaxHeight()
                            .padding(end = 16.dp, bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        chromeContent()
                    }
                }
            } else {
                stageContent(Modifier.weight(1f).fillMaxWidth())
                if (!immersiveModeState.isImmersive) {
                    chromeContent()
                }
            }
        }
    )

    AnnotationPanels(
        component = component,
        annotationFieldState = annotationFieldState,
        onAnnotationEditingSync = syncAnnotationState,
    )

    TextCardExportSheet(
        visible = showExportSheet,
        component = component,
        onDismiss = { showExportSheet = false }
    )
    RecentProjectsSheet(
        visible = showRecentProjects,
        component = component,
        onDismiss = { showRecentProjects = false },
    )
    LoadingDialog(
        visible = component.isSaving || component.isPreparingHandoff ||
            component.isLoadingProject || component.isClosing,
        onCancelLoading = component::cancelSaving,
        canCancel = component.isSaving
    )
    EnhancedAlertDialog(
        visible = component.showExitSaveFailure,
        onDismissRequest = component::continueEditing,
        title = { Text(stringResource(R.string.textcard_save_failed)) },
        text = { Text(stringResource(CoreR.string.image_not_saved_sub)) },
        dismissButton = {
            CancelButton(
                text = stringResource(CoreR.string.stay),
                onClick = component::continueEditing,
            )
        },
        confirmButton = {
            OneBoxDangerButton(
                text = stringResource(CoreR.string.exit),
                onClick = component::discardAfterSaveFailure,
            )
        },
    )
    MarkdownCardEditorSheet(
        visible = showMarkdownEditor,
        initialMarkdown = component.document.body.content,
        onDismiss = { showMarkdownEditor = false },
        onSave = { markdown ->
            component.updateMarkdownBody(markdown)
        },
    )
    }
    }
}

private fun TextFieldState.modelStyles() = textStyles
    .getSpanStyles(TextRange(0, text.length))
    .mapNotNull { it.toTextStyleSpan() }

private fun TextFieldState.replaceWith(block: TextBlock, previousSelection: TextRange) {
    edit {
        replace(0, length, block.content)
        block.styleSpans.forEach { span ->
            span.clamped(block.content.length)?.let { clamped ->
                addStyle(clamped.toSpanStyle(), clamped.start, clamped.end)
            }
        }
        selection = TextRange(
            previousSelection.start.coerceIn(0, block.content.length),
            previousSelection.end.coerceIn(0, block.content.length)
        )
    }
}

@Composable
private fun EditorBottomBar(
    component: TextCardComponent,
    isCanvasEditing: Boolean,
    onDoneEditing: () -> Unit,
    onPanelClick: (EditorPanel) -> Unit,
    onExportClick: () -> Unit,
    panelContent: @Composable (EditorPanel) -> Unit,
) {
    if (isCanvasEditing) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .glassDense(shape = ThemeCorners(topStart = 24.dp, topEnd = 24.dp))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.textcard_canvas_editing_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            PrimaryButton(
                text = stringResource(R.string.textcard_draw_done),
                onClick = onDoneEditing,
            )
        }
        return
    }

    val panels = listOf(
        EditorPanel.Stationery,
        EditorPanel.Content,
        EditorPanel.Layout,
        EditorPanel.Annotation,
    )
    val tabs = panels.map { panel ->
        GlassEditorTab(
            id = panel.name,
            label = stringResource(panel.labelRes()),
            icon = panel.icon(),
        )
    }
    val activePanel = component.activePanel
    val activeTabId = when {
        component.annotationEditor.isActive -> EditorPanel.Annotation.name
        activePanel != null -> activePanel.name
        else -> null
    }
    GlassEditorBottomChrome(
        tabs = tabs,
        activeTabId = activeTabId,
        panelVisible = activePanel != null && activePanel != EditorPanel.Annotation,
        maxPanelHeight = 300.dp,
        onTabClick = { tabId ->
            val panel = panels.firstOrNull { it.name == tabId } ?: return@GlassEditorBottomChrome
            if (panel == EditorPanel.Annotation) {
                component.annotationEditor.toggle()
            } else {
                if (panel == EditorPanel.Content && component.selectedRole == null) {
                    component.selectRole(TextCardRole.Body)
                }
                onPanelClick(panel)
            }
        },
        trailingAction = {
            PrimaryButton(
                text = stringResource(R.string.textcard_export_action),
                onClick = onExportClick,
                icon = {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSave,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.width(16.dp),
                    )
                },
            )
        },
        panelContent = { tabId ->
            panels.firstOrNull { it.name == tabId }?.let { panel ->
                panelContent(panel)
            }
        },
    )
}

@Composable
private fun LayoutStatus(component: TextCardComponent) {
    if (component.layoutError != null) {
        Text(
            text = stringResource(R.string.textcard_layout_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(24.dp)
        )
    } else {
        EnhancedLoadingIndicator()
    }
}

private fun EditorPanel.icon(): ImageVector = when (this) {
    EditorPanel.Stationery -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTextCard
    EditorPanel.Content -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineText
    EditorPanel.Layout -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCrop
    EditorPanel.Annotation -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkupLayers
}

private fun EditorPanel.labelRes(): Int = when (this) {
    EditorPanel.Stationery -> R.string.textcard_tab_background
    EditorPanel.Content -> R.string.textcard_tab_content
    EditorPanel.Layout -> R.string.textcard_tab_layout
    EditorPanel.Annotation -> R.string.textcard_tab_annotations
}
