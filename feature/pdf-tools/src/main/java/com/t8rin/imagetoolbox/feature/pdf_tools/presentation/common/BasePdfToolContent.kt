/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexBoxConfig
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.wanbaohe.pdftools.ui.cleanPdfTitle
import com.wanbaohe.pdftools.ui.LocalPdfCompactControls
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.ui.utils.content_pickers.ResultLauncher
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.dialogs.ExitBackHandler
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.PasswordRequestDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.FileNotPickedWidget
import com.wanbaohe.core.ui.widget.other.TopAppBarEmoji
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.pdftools.audio.PaperFlipSoundHost
import com.wanbaohe.pdftools.audio.PaperFlipSoundToggleButton

private const val PDF_TAB_OPTIONS = "pdf_options"

@Composable
internal fun BasePdfToolContent(
    component: BasePdfToolComponent,
    contentPicker: ResultLauncher,
    isPickedAlready: Boolean,
    canShowScreenData: Boolean,
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    topAppBarPersistentActions: @Composable RowScope.() -> Unit = {},
    imagePreview: @Composable () -> Unit = {},
    placeImagePreview: Boolean = false,
    showImagePreviewAsStickyHeader: Boolean = false,
    controls: (@Composable ColumnScope.(LazyListState) -> Unit)? = null,
    canSave: Boolean = true,
    canShare: Boolean = canSave,
    onFilledPassword: () -> Unit = {},
    forceImagePreviewToMax: Boolean = false,
    placeControlsSeparately: Boolean = false,
    addHorizontalCutoutPaddingIfNoPreview: Boolean = placeImagePreview && showImagePreviewAsStickyHeader,
    secondaryButtonIcon: ImageVector = Icons.Outlined.LineFileOpen,
    secondaryButtonText: String = stringResource(R.string.pick_file),
    noDataText: String = stringResource(R.string.pick_file_to_start),
    onPrimaryButtonClick: (() -> Unit)? = null,
    drawBottomShadow: Boolean = true,
    shareDialogTitle: String = "PDF",
    shareDialogIcon: ImageVector = Icons.Outlined.LinePdf,
    noDataOverlay: (@Composable () -> Unit)? = null,
    controlsScrollable: Boolean = true,
    primaryButtonText: String = stringResource(R.string.save),
    primaryButtonIcon: ImageVector = Icons.Outlined.LineSave,
    showPaperSoundToggle: Boolean = false,
) {
    PaperFlipSoundHost()

    val saveLauncher = rememberFileCreator(
        mimeType = component.mimeType,
        onSuccess = component::saveTo
    )

    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    val onBack: () -> Unit = {
        if (component.haveChanges) showExitDialog = true
        else component.onGoBack()
    }

    AutoFilePicker(
        onAutoPick = contentPicker::launch,
        isPickedAlready = isPickedAlready
    )

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    LaunchedEffect(component) {
        snapshotFlow { isRtl }.collect { component.updateIsRtl(it) }
    }

    val immersiveModeState = rememberImmersiveModeState()
    val listState = rememberLazyListState()
    val controlsScrollState = rememberScrollState()
    var editSheetData by remember { mutableStateOf(emptyList<Uri>()) }

    val hasPreviewStage = canShowScreenData && placeImagePreview
    val hasBottomPanelControls = hasPreviewStage && controls != null
    val showBottomChrome = canShowScreenData && hasBottomPanelControls
    val showWorkspaceChrome = canShowScreenData && !hasPreviewStage

    val optionsLabel = stringResource(R.string.options)
    val bottomTabs = remember(optionsLabel) {
        listOf(GlassEditorTab(id = PDF_TAB_OPTIONS, label = optionsLabel, icon = Icons.Outlined.LineTune))
    }
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(PDF_TAB_OPTIONS) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }

    val closeLabel = stringResource(R.string.close)
    val primaryClick: () -> Unit = onPrimaryButtonClick ?: {
        saveLauncher.make(component.createTargetFilename())
    }

    val shareButton: @Composable () -> Unit = {
        if (canShowScreenData && canShare) {
            ShareButton(
                enabled = canShare,
                onShare = {
                    component.performSharing(
                        onSuccess = AppToastHost::showConfetti,
                        onFailure = AppToastHost::showFailureToast
                    )
                },
                onEdit = {
                    component.prepareForSharing(
                        onSuccess = { editSheetData = it },
                        onFailure = AppToastHost::showFailureToast
                    )
                },
                dialogTitle = shareDialogTitle,
                dialogIcon = shareDialogIcon
            )
        }
    }

    val primaryTrailingAction: @Composable () -> Unit = {
        if (canSave || controls != null) {
            PdfExportButtons(
                primaryButtonText = primaryButtonText,
                primaryButtonIcon = primaryButtonIcon,
                secondaryButtonText = secondaryButtonText,
                secondaryButtonIcon = secondaryButtonIcon,
                canSave = canSave,
                showSave = controls != null,
                onSave = primaryClick,
                onPickFile = contentPicker::launch,
            )
        } else {
            OnePrimaryButton(
                text = secondaryButtonText.ifBlank { stringResource(R.string.pick_file) },
                leadingIcon = secondaryButtonIcon,
                onClick = contentPicker::launch,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BaseScreen(
            title = {
                Text(
                    text = if (component.isImageLoading) {
                        stringResource(R.string.loading)
                    } else {
                        cleanPdfTitle(title) ?: title
                    },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            onGoBack = onBack,
            type = EnhancedTopAppBarType.Center,
            showNavigationBarsPadding = false,
            isShowDefaultActions = false,
            isBackHandler = false,
            consumeImeInsets = true,
            immersiveModeState = immersiveModeState,
            actions = {
                if (canShowScreenData) {
                    topAppBarPersistentActions()
                    if (showPaperSoundToggle) PaperFlipSoundToggleButton()
                    shareButton()
                    actions()
                } else {
                    TopAppBarEmoji()
                }
            },
            bottomBar = {
                if (immersiveModeState.isUiVisible) {
                    when {
                        !canShowScreenData -> GlassEditorBottomChrome(
                            tabs = emptyList(),
                            activeTabId = null,
                            onTabClick = {},
                            trailingAction = {
                                OnePrimaryButton(
                                    text = secondaryButtonText.ifBlank { stringResource(R.string.pick_file) },
                                    leadingIcon = secondaryButtonIcon,
                                    onClick = contentPicker::launch,
                                )
                            },
                            panelContent = null,
                        )

                        showWorkspaceChrome -> GlassEditorBottomChrome(
                            tabs = emptyList(),
                            activeTabId = null,
                            onTabClick = {},
                            trailingAction = {
                                PdfExportButtons(
                                    primaryButtonText = primaryButtonText,
                                    primaryButtonIcon = primaryButtonIcon,
                                    secondaryButtonText = secondaryButtonText,
                                    secondaryButtonIcon = secondaryButtonIcon,
                                    canSave = canSave,
                                    showSave = controls != null,
                                    onSave = primaryClick,
                                    onPickFile = contentPicker::launch,
                                )
                            },
                            panelContent = null,
                        )

                        hasBottomPanelControls -> BoxWithConstraints {
                            if (maxWidth < 840.dp) {
                                GlassEditorBottomChrome(
                                    tabs = bottomTabs,
                                    activeTabId = activeBottomTab,
                                    onTabClick = { tabId ->
                                        activeBottomTab = if (activeBottomTab == tabId) null else tabId
                                    },
                                    maxPanelHeight = 290.dp,
                                    trailingAction = {
                                        PdfExportButtons(
                                            primaryButtonText = primaryButtonText,
                                            primaryButtonIcon = primaryButtonIcon,
                                            secondaryButtonText = secondaryButtonText,
                                            secondaryButtonIcon = secondaryButtonIcon,
                                            canSave = canSave,
                                            showSave = true,
                                            onSave = primaryClick,
                                            onPickFile = contentPicker::launch,
                                        )
                                    },
                                    panelContent = { tabId ->
                                        if (tabId == PDF_TAB_OPTIONS) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .verticalScroll(controlsScrollState),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                controls(this, listState)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val isWideTwoPane = hasBottomPanelControls && maxWidth >= 840.dp
                val bodyMaxHeight = maxHeight
                    val isBottomChromeConsumingNav = immersiveModeState.isUiVisible && (
                        !canShowScreenData || showWorkspaceChrome || (hasBottomPanelControls && !isWideTwoPane)
                    )

                    when {
                        !canShowScreenData -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (!isBottomChromeConsumingNav) Modifier.navigationBarsPadding() else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                FileNotPickedWidget(
                                    text = noDataText,
                                    onPickFile = contentPicker::launch
                                )
                            }
                        }

                        isWideTwoPane -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                            ) {
                                PdfPreviewStage(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .then(if (!immersiveModeState.isUiVisible) Modifier.statusBarsPadding() else Modifier),
                                    onStageBlankTap = { immersiveModeState.toggle() },
                                    showFloatingBar = immersiveModeState.isUiVisible,
                                    floatingBarExpanded = floatingBarExpanded,
                                    onFloatingBarExpandedChange = { floatingBarExpanded = it },
                                    expandDescription = secondaryButtonText,
                                    collapseDescription = closeLabel,
                                    secondaryButtonIcon = secondaryButtonIcon,
                                    onPickFile = contentPicker::launch,
                                    imagePreview = imagePreview,
                                )
                                GlassSurface(
                                    modifier = Modifier
                                        .width(if (bodyMaxHeight < 380.dp) 320.dp else 336.dp)
                                        .fillMaxHeight()
                                        .then(if (!immersiveModeState.isUiVisible) Modifier.statusBarsPadding() else Modifier)
                                        .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                    shape = ShapeDefaults.large,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    style = GlassStyle.Thin,
                                    borderWidth = 0.dp,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .verticalScroll(controlsScrollState),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            controls(this, listState)
                                        }
                                        primaryTrailingAction()
                                    }
                                }
                            }
                        }

                        hasPreviewStage -> {
                            PdfPreviewStage(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (!isBottomChromeConsumingNav) Modifier.navigationBarsPadding() else Modifier)
                                    .then(if (!immersiveModeState.isUiVisible) Modifier.statusBarsPadding() else Modifier),
                                onStageBlankTap = {
                                    if (hasBottomPanelControls && activeBottomTab != null) {
                                        activeBottomTab = null
                                    } else {
                                        immersiveModeState.toggle()
                                    }
                                },
                                showFloatingBar = immersiveModeState.isUiVisible,
                                floatingBarExpanded = floatingBarExpanded,
                                onFloatingBarExpandedChange = { floatingBarExpanded = it },
                                expandDescription = secondaryButtonText,
                                collapseDescription = closeLabel,
                                secondaryButtonIcon = secondaryButtonIcon,
                                onPickFile = contentPicker::launch,
                                imagePreview = imagePreview,
                            )
                        }

                        else -> {
                        val isCompactBody = !controlsScrollable && bodyMaxHeight < 380.dp
                        CompositionLocalProvider(LocalPdfCompactControls provides isCompactBody) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (!isBottomChromeConsumingNav) Modifier.navigationBarsPadding() else Modifier)
                                    .padding(
                                        horizontal = if (isCompactBody) 8.dp else 12.dp,
                                        vertical = if (isCompactBody) 2.dp else 8.dp,
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (controlsScrollable) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .widthIn(max = 680.dp)
                                            .verticalScroll(controlsScrollState),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        controls?.invoke(this, listState)
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            controls?.invoke(this, listState)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                    }

                noDataOverlay?.invoke()
            }
        }

        ProcessImagesPreferenceSheet(
            uris = editSheetData,
            visible = editSheetData.isNotEmpty(),
            onDismiss = { editSheetData = emptyList() },
            extraDataType = component.extraDataType,
            onNavigate = component.onNavigate
        )
    }

    LoadingDialog(
        visible = component.isSaving,
        onCancelLoading = component::cancelSaving
    )

    BackHandler(enabled = immersiveModeState.isImmersive) {
        immersiveModeState.exitImmersive()
    }
    ExitBackHandler(
        enabled = component.haveChanges && !immersiveModeState.isImmersive,
        onBack = onBack
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog
    )

    PasswordRequestDialog(
        isVisible = component.showPasswordRequestDialog,
        onDismiss = {
            component.hidePasswordRequestDialog()
            component.onGoBack()
        },
        onFillPassword = {
            component.setPassword(it)
            onFilledPassword()
        }
    )
}

@Composable
private fun PdfPreviewStage(
    onStageBlankTap: () -> Unit,
    showFloatingBar: Boolean,
    floatingBarExpanded: Boolean,
    onFloatingBarExpandedChange: (Boolean) -> Unit,
    expandDescription: String,
    collapseDescription: String,
    secondaryButtonIcon: ImageVector,
    onPickFile: () -> Unit,
    imagePreview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onStageBlankTap,
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .padding(
                    top = if (showFloatingBar) 56.dp else 8.dp,
                    bottom = 8.dp,
                    start = 8.dp,
                    end = 8.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            imagePreview()
        }

        if (showFloatingBar) {
            CollapsibleFloatingBar(
                expanded = floatingBarExpanded,
                onExpandedChange = onFloatingBarExpandedChange,
                expandContentDescription = expandDescription,
                collapseContentDescription = collapseDescription,
                collapsedIcon = secondaryButtonIcon,
                collapseIcon = Icons.Outlined.LineKeyboardArrowUp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
            ) {
                EnhancedIconButton(
                    onClick = onPickFile,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = secondaryButtonIcon,
                        contentDescription = expandDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfExportButtons(
    primaryButtonText: String,
    primaryButtonIcon: ImageVector,
    secondaryButtonText: String,
    secondaryButtonIcon: ImageVector,
    canSave: Boolean,
    showSave: Boolean,
    onSave: () -> Unit,
    onPickFile: () -> Unit,
) {
    val safeSecondaryText = secondaryButtonText.ifBlank { stringResource(R.string.pick_file) }
    val autoSize = TextAutoSize.StepBased(
        minFontSize = 12.sp,
        maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
        stepSize = 0.5.sp,
    )
    FlexBox(
        config = FlexBoxConfig {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            alignItems(FlexAlignItems.Center)
            columnGap(8.dp)
            rowGap(6.dp)
        },
    ) {
        if (showSave) {
            OneSecondaryButton(
                text = safeSecondaryText,
                onClick = onPickFile,
                leadingIcon = secondaryButtonIcon,
                textAutoSize = autoSize,
            )
            OnePrimaryButton(
                text = primaryButtonText.ifBlank { stringResource(R.string.save) },
                onClick = onSave,
                enabled = canSave,
                leadingIcon = primaryButtonIcon,
                textAutoSize = autoSize,
            )
        }
    }
}
