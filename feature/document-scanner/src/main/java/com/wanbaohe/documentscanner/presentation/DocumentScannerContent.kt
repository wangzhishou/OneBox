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

package com.wanbaohe.documentscanner.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageToText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDocumentScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.helper.rememberDocumentScanner
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.FileNotPickedWidget
import com.wanbaohe.core.ui.widget.image.ImagePager
import com.wanbaohe.core.ui.widget.image.UrisPreview
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.text.AutoSizeText
import com.wanbaohe.documentscanner.presentation.screenLogic.DocumentScannerComponent

private const val TAB_PDF = "pdf"

@Composable
fun DocumentScannerContent(
    component: DocumentScannerComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val savePdfLauncher = rememberFileCreator(
        mimeType = MimeType.Pdf,
        onSuccess = { uri ->
            component.savePdfTo(
                uri = uri,
                onResult = component::parseFileSaveResult,
            )
        },
    )

    val documentScanner = rememberDocumentScanner {
        component.parseScanResult(it)
    }
    val additionalDocumentScanner = rememberDocumentScanner {
        component.addScanResult(it)
    }

    AutoFilePicker(
        onAutoPick = documentScanner::scan,
        isPickedAlready = false,
    )

    val immersiveModeState = rememberImmersiveModeState()
    val isPortrait by isPortraitOrientationAsState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(null) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var selectedUriForPreview by remember { mutableStateOf<Uri?>(null) }
    val saveLocation = rememberExportSaveLocationState()

    val hasData = component.uris.isNotEmpty()
    val isExportEnabled = hasData && !component.isSaving

    val onBack: () -> Unit = {
        when {
            hasData && activeBottomTab != null -> activeBottomTab = null
            hasData && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_PDF,
            label = stringResource(CoreRes.string.save_as_pdf),
            icon = CoreIcons.Outlined.LinePdf,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.document_scanner),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasData) {
                Box {
                    GlassIconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineMore,
                            contentDescription = stringResource(CoreRes.string.edit),
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.shareBitmaps(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share_as_pdf)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LinePdf, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.sharePdf(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.save_as_pdf)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineSave, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                savePdfLauncher.make(component.generatePdfFilename())
                            },
                        )
                        component.uris.singleOrNull()?.let { uri ->
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.recognize_text)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.ImageToText, contentDescription = null)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    component.onNavigate(Screen.OnDeviceOcr(initialUri = uri))
                                },
                            )
                        }
                    }
                }
            }
        },
    ) {
        if (!hasData) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                FileNotPickedWidget(
                    onPickFile = documentScanner::scan,
                    text = stringResource(CoreRes.string.click_to_start_scanning),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (activeBottomTab != null) {
                                activeBottomTab = null
                            } else {
                                immersiveModeState.toggle()
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                UrisPreview(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 56.dp),
                    uris = component.uris,
                    isPortrait = isPortrait,
                    onRemoveUri = component::removeImageUri,
                    onAddUris = additionalDocumentScanner::scan,
                    addUrisContent = { width ->
                        Icon(
                            imageVector = CoreIcons.Rounded.AddPhotoAlt,
                            contentDescription = stringResource(CoreRes.string.add),
                            modifier = Modifier.size(width / 3f),
                        )
                    },
                    onClickUri = { uri -> selectedUriForPreview = uri },
                )

                if (immersiveModeState.isUiVisible) {
                    CollapsibleFloatingBar(
                        expanded = floatingBarExpanded,
                        onExpandedChange = { floatingBarExpanded = it },
                        expandContentDescription = stringResource(CoreRes.string.edit),
                        collapseContentDescription = stringResource(CoreRes.string.close),
                        collapsedIcon = CoreIcons.Outlined.LineTune,
                        collapseIcon = CoreIcons.Outlined.LineKeyboardArrowUp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                    ) {
                        component.uris.singleOrNull()?.let { uri ->
                            EnhancedIconButton(
                                onClick = {
                                    component.onNavigate(Screen.OnDeviceOcr(initialUri = uri))
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.ImageToText,
                                    contentDescription = stringResource(CoreRes.string.recognize_text),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        EnhancedIconButton(
                            onClick = documentScanner::scan,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineDocumentScanner,
                                contentDescription = stringResource(CoreRes.string.start_scanning),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    onTabClick = { tabId ->
                        activeBottomTab = if (activeBottomTab == tabId) null else tabId
                    },
                    maxPanelHeight = 240.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = isExportEnabled,
                            onClick = { showExportSheet = true },
                            icon = {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineSave,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.width(16.dp),
                                )
                            },
                        )
                    },
                    panelContent = {
                        val label = stringResource(CoreRes.string.save_as_pdf)
                        EditorPagedPanel(
                            tabs = remember(label) {
                                listOf(EditorPanelTab(id = TAB_PDF, label = label))
                            },
                            userScrollEnabled = false,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlassTonalButton(
                                    onClick = { component.sharePdf(showConfetti) },
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    shape = ShapeDefaults.top,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LineShare,
                                        contentDescription = stringResource(CoreRes.string.share_as_pdf),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    AutoSizeText(
                                        text = stringResource(CoreRes.string.share_as_pdf),
                                        maxLines = 1,
                                    )
                                }
                                GlassTonalButton(
                                    onClick = { savePdfLauncher.make(component.generatePdfFilename()) },
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    shape = ShapeDefaults.bottom,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LinePdf,
                                        contentDescription = stringResource(CoreRes.string.save_as_pdf),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    AutoSizeText(
                                        text = stringResource(CoreRes.string.save_as_pdf),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    ImagePager(
        visible = selectedUriForPreview != null,
        selectedUri = selectedUriForPreview,
        uris = component.uris,
        onNavigate = {
            selectedUriForPreview = null
            component.onNavigate(it)
        },
        onUriSelected = { selectedUriForPreview = it },
        onShare = component::shareUri,
        onDismiss = { selectedUriForPreview = null },
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = imageExportConfigOf(
            format = component.imageFormat,
            quality = component.quality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = component.uris.size.coerceAtLeast(1),
        ),
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.quality) {
                component.setQuality(nextQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmaps(
                oneTimeSaveLocationUri = saveLocation.uri,
                onComplete = component::parseSaveResults,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmaps(showConfetti)
        },
        saveEnabled = isExportEnabled,
        shareEnabled = isExportEnabled,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
    )
}
