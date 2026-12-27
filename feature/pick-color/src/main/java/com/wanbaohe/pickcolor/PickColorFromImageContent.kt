/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.pickcolor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.t8rin.imagetoolbox.core.settings.presentation.model.PicturePickerMode
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.buttons.PanModeButton
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.OneTimeImagePickingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.glass.*
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.pickcolor.study.Marks
import com.wanbaohe.pickcolor.study.StudyEditor
import com.wanbaohe.pickcolor.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
fun PickColorFromImageContent(component: PickColorFromImageComponent) {
    val picker = rememberImagePicker { uri: Uri -> component.load(uri) }
    AutoFilePicker(onAutoPick = picker::pickImage, isPickedAlready = component.initialUri != null || component.editor != null)
    var pickingOptions by rememberSaveable { mutableStateOf(false) }
    val editor = component.editor
    val tab = component.tab
    if (editor == null && !component.isImageLoading) {
        val title = stringResource(CoreR.string.color_study_valley)
        val caption = stringResource(CoreR.string.color_study_demo)
        LaunchedEffect(component, title, caption) { component.loadExample(title, caption) }
    }
    val immersive = rememberImmersiveModeState()
    var expanded by rememberSaveable(editor, tab) { mutableStateOf(false) }
    val sheets = remember(editor) { OutputSheets() }
    val usable = editor != null && (tab == PickColorTab.PICK || editor.study.samples.isNotEmpty())
    val back = {
        when {
            expanded -> expanded = false
            immersive.isImmersive -> immersive.exitImmersive()
            else -> component.back()
        }
    }
    BackHandler(onBack = back)
    LaunchedEffect(component) {
        snapshotFlow { component.color }.collectLatest { color ->
            if (color.isSpecified && component.editor != null) {
                delay(800)
                component.recordColor(color)
            }
        }
    }
    LaunchedEffect(component.failed) {
        if (component.failed) {
            AppToastHost.showFailureToast(CoreR.string.attachment_decode_failed)
            component.clearError()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp || (maxWidth >= 680.dp && maxWidth > maxHeight)
        val bottomBar: @Composable () -> Unit = {
            if (immersive.isUiVisible) {
                PickerBottomBar(
                    component = component,
                    showPanel = usable && expanded && !wide,
                    panelHeight = (maxHeight * .39f).coerceAtMost(364.dp),
                    onTab = { next ->
                        when {
                            next != tab -> {
                                expanded = false
                                component.selectTab(next)
                            }
                            tab == PickColorTab.HISTORY -> Unit
                            editor == null -> component.useExample()
                            usable && !wide -> expanded = !expanded
                        }
                    },
                    onExport = { sheets.export = true },
                    onCollapse = { expanded = false }
                )
            }
        }
        if (tab == PickColorTab.HISTORY) {
            PickColorHistoryContent(
                history = component.history,
                currentArgb = component.color.takeIf { it.isSpecified }?.toArgb(),
                bottomBar = bottomBar,
                onBack = back,
                onSelect = component::applyHistoryColor,
                onToggleFavorite = component::toggleFavorite,
                onRemove = component::removeHistoryEntry,
                onClear = component::clearHistory
            )
        } else {
            BaseScreen(
                title = stringResource(R.string.pick_color_title),
                onGoBack = back,
                isBackHandler = false,
                isShowDefaultActions = false,
                showNavigationBarsPadding = false,
                consumeImeInsets = true,
                immersiveModeState = immersive,
                bottomBar = bottomBar,
                actions = {
                    if (editor != null) {
                        StudyMenu(component, sheets, { pickingOptions = true }) {
                            expanded = false
                            editor.reset()
                        }
                    } else if (tab == PickColorTab.STUDY) {
                        component.example?.let { MarkVisibilityButton(it) }
                    }
                }
            ) {
                if (editor == null) {
                    PickColorEmptyContent(
                        example = component.example,
                        showStudy = tab == PickColorTab.STUDY,
                        recentColors = remember(component.history) { component.history.take(12) },
                        onExample = component::useExample,
                        onPickImage = picker::pickImage,
                        onTakePhoto = {
                            picker.pickImageWithMode(Picker.Single, PicturePickerMode.CameraCapture)
                        },
                        onShowHistory = { component.selectTab(PickColorTab.HISTORY) },
                        onToggleFavorite = component::toggleFavorite,
                        onRemove = component::removeHistoryEntry
                    )
                } else {
                    EditorWorkspace(
                        component, editor, wide, expanded, immersive.isImmersive,
                        onPick = picker::pickImage,
                        onChooseSource = { pickingOptions = true },
                        onToggle = { expanded = !expanded },
                        onZoom = { sheets.zoom = true },
                        onBlank = {
                            if (expanded) expanded = false else immersive.toggle()
                        }
                    )
                }
            }
        }
    }
    OneTimeImagePickingDialog(
        visible = pickingOptions, onDismiss = { pickingOptions = false },
        picker = Picker.Single, imagePicker = picker
    )
    if (editor != null) StudyOutput(component, editor, sheets)
    LoadingDialog(
        visible = component.isImageLoading || component.exporting,
        isForSaving = component.exporting, canCancel = false
    )
}

@Composable
private fun EditorWorkspace(
    component: PickColorFromImageComponent,
    editor: StudyEditor,
    wide: Boolean,
    expanded: Boolean,
    immersive: Boolean,
    onPick: () -> Unit,
    onChooseSource: () -> Unit,
    onToggle: () -> Unit,
    onZoom: () -> Unit,
    onBlank: () -> Unit,
) {
    var pan by rememberSaveable(editor) { mutableStateOf(false) }
    val study = component.tab == PickColorTab.STUDY
    val available = !study || editor.study.samples.isNotEmpty()
    val margin = AppTheme.dimens.pageHorizontal
    val latestBlank by rememberUpdatedState(onBlank)
    Row(
        Modifier.fillMaxSize()
            .then(if (immersive) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
            .padding(horizontal = if (immersive) 0.dp else margin, vertical = if (immersive) 0.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap),
    ) {
        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!immersive && (!expanded || wide)) {
                StageBar(
                    studyEditor = editor.takeIf { study },
                    showToggle = !wide && available,
                    available = available,
                    pan = pan,
                    onPick = onPick,
                    onChooseSource = onChooseSource,
                    onPan = { pan = !pan },
                    onToggle = onToggle,
                    onZoom = onZoom,
                )
                Spacer(Modifier.height(8.dp))
            }
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .then(if (study || !pan) Modifier.pointerInput(Unit) {
                        detectTapGestures(onTap = { latestBlank() })
                    } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !available -> Text(stringResource(CoreR.string.color_study_empty))
                    study -> StudyStage(editor, Modifier.fillMaxSize(), immersive = immersive)
                    else -> PickerStage(component, editor.source.image, pan, Modifier.fillMaxSize(), onBlank)
                }
            }
            if (!study && !immersive && !wide) {
                Spacer(Modifier.height(8.dp))
                PickerReadout(component, expanded, onToggle)
            }
        }
        if (wide && available && !immersive) {
            GlassSurface(
                Modifier.width(320.dp).fillMaxHeight(),
                style = GlassStyle.Medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (study) StudyControls(editor, wide = true, onCollapse = null)
                    else {
                        PickerReadout(component, true, null)
                        PickerDetails(component)
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkVisibilityButton(editor: StudyEditor) {
    val visible = editor.study.marks != Marks.NONE
    GlassIconToggleButton(
        checked = visible,
        onCheckedChange = editor::setMarksVisible,
        glassBorderWidth = 0.dp,
    ) {
        Icon(
            if (visible) Icons.Outlined.LineVisibility else Icons.Outlined.LineVisibilityOff,
            contentDescription = stringResource(CoreR.string.color_study_marks),
        )
    }
}

@Composable
private fun StageBar(
    studyEditor: StudyEditor?,
    showToggle: Boolean,
    available: Boolean,
    pan: Boolean,
    onPick: () -> Unit,
    onChooseSource: () -> Unit,
    onPan: () -> Unit,
    onToggle: () -> Unit,
    onZoom: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(true) }
    CollapsibleFloatingBar(
        expanded = open, onExpandedChange = { open = it },
        expandContentDescription = stringResource(CoreR.string.expand),
        collapseContentDescription = stringResource(CoreR.string.robot_quick_hide)
    ) {
        Box(
            Modifier.size(48.dp).combinedClickable(onClick = onPick, onLongClick = onChooseSource),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.LinePhotoLibrary, stringResource(R.string.pick_image_alt)) }
        if (studyEditor == null) PanModeButton(pan, onPan, contentDescription = stringResource(R.string.pick_color_pan_mode))
        if (showToggle) {
            GlassIconButton(onClick = onToggle, showBackground = false) {
                Icon(Icons.Outlined.LineTune, stringResource(if (studyEditor != null) R.string.layout else R.string.image_palette))
            }
        }
        if (studyEditor != null && available) {
            MarkVisibilityButton(studyEditor)
            GlassIconButton(onClick = onZoom, showBackground = false) {
                Icon(Icons.Outlined.LineZoomIn, stringResource(R.string.zoom))
            }
        }
    }
}

@Composable
private fun PickerBottomBar(
    component: PickColorFromImageComponent,
    showPanel: Boolean,
    panelHeight: Dp,
    onTab: (PickColorTab) -> Unit,
    onExport: () -> Unit,
    onCollapse: () -> Unit,
) {
    val editor = component.editor
    val tab = component.tab
    val tabs = listOf(
        GlassEditorTab(PickColorTab.STUDY.name, stringResource(CoreR.string.color_study_tab), Icons.Outlined.LinePaletteTools),
        GlassEditorTab(PickColorTab.PICK.name, stringResource(R.string.pick_color_tab_pick), Icons.Outlined.LinePickColor),
        GlassEditorTab(PickColorTab.HISTORY.name, stringResource(R.string.pick_color_tab_history), Icons.Outlined.LineHistory),
    )
    GlassEditorBottomChrome(
        tabs = tabs, activeTabId = tab.name,
        onTabClick = { onTab(PickColorTab.valueOf(it)) },
        panelVisible = showPanel, maxPanelHeight = panelHeight,
        panelContent = { id ->
            if (editor != null && tab.name == id) {
                if (tab == PickColorTab.PICK) PickerDetails(component)
                if (tab == PickColorTab.STUDY) StudyControls(editor, wide = false, onCollapse = onCollapse)
            }
        },
        trailingAction = {
            if (tab == PickColorTab.STUDY && editor != null && editor.study.samples.isNotEmpty()) {
                GlassTonalButton(
                    onClick = onExport, enabled = !editor.busy && !component.exporting,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    borderWidth = 0.dp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Outlined.LineSave, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.export), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    )
}
