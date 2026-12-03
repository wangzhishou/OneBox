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

package com.t8rin.imagetoolbox.feature.document_scanner.presentation

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageToText
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.helper.rememberDocumentScanner
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.AdaptiveLayoutScreen
import com.wanbaohe.core.ui.widget.buttons.BottomButtonsBlock
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.FileNotPickedWidget
import com.wanbaohe.core.ui.widget.image.ImagePager
import com.wanbaohe.core.ui.widget.image.UrisPreview
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.flatGlassContainer
import com.wanbaohe.core.ui.widget.other.TopAppBarEmoji
import com.wanbaohe.core.ui.widget.text.AutoSizeText
import com.wanbaohe.core.ui.widget.text.marquee
import com.t8rin.imagetoolbox.feature.document_scanner.presentation.screenLogic.DocumentScannerComponent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDocumentScanner


@Composable
fun DocumentScannerContent(
    component: DocumentScannerComponent
) {

    val showConfetti: () -> Unit = AppToastHost::showConfetti

    var showExitDialog by rememberSaveable { mutableStateOf(false) }

    val onBack = {
        if (component.haveChanges) showExitDialog = true
        else component.onGoBack()
    }

    val savePdfLauncher = rememberFileCreator(
        mimeType = MimeType.Pdf,
        onSuccess = { uri ->
            component.savePdfTo(
                uri = uri,
                onResult = component::parseFileSaveResult
            )
        }
    )

    val documentScanner = rememberDocumentScanner {
        component.parseScanResult(it)
    }

    val additionalDocumentScanner = rememberDocumentScanner {
        component.addScanResult(it)
    }

    AutoFilePicker(
        onAutoPick = documentScanner::scan,
        isPickedAlready = false
    )

    val isPortrait by isPortraitOrientationAsState()

    val saveBitmaps: (oneTimeSaveLocationUri: String?) -> Unit = {
        component.saveBitmaps(
            oneTimeSaveLocationUri = it,
            onComplete = component::parseSaveResults
        )
    }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    val saveLocation = rememberExportSaveLocationState()

    AdaptiveLayoutScreen(
        shouldDisableBackHandler = !component.haveChanges,
        title = {
            Text(
                text = stringResource(R.string.document_scanner),
                modifier = Modifier.marquee()
            )
        },
        topAppBarPersistentActions = {
            TopAppBarEmoji()
        },
        onGoBack = onBack,
        actions = {},
        imagePreview = {},
        showImagePreviewAsStickyHeader = false,
        placeImagePreview = false,
        addHorizontalCutoutPaddingIfNoPreview = false,
        noDataControls = {
            FileNotPickedWidget(
                onPickFile = documentScanner::scan,
                text = stringResource(R.string.click_to_start_scanning)
            )
        },
        controls = {
            var selectedUriForPreview by remember {
                mutableStateOf<Uri?>(null)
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
                onDismiss = { selectedUriForPreview = null }
            )
            Spacer(modifier = Modifier.height(24.dp))
            UrisPreview(
                uris = component.uris,
                isPortrait = isPortrait,
                onRemoveUri = component::removeImageUri,
                onAddUris = additionalDocumentScanner::scan,
                addUrisContent = { width ->
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.AddPhotoAlt,
                        contentDescription = stringResource(R.string.add),
                        modifier = Modifier.size(width / 3f)
                    )
                },
                onClickUri = { uri ->
                    selectedUriForPreview = uri
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            component.uris.singleOrNull()?.let { uri ->
                GlassTonalButton(
                    onClick = {
                        component.onNavigate(Screen.OnDeviceOcr(initialUri = uri))
                    },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ImageToText,
                        contentDescription = stringResource(R.string.recognize_text)
                    )
                    Spacer(Modifier.width(8.dp))
                    AutoSizeText(
                        text = stringResource(R.string.recognize_text),
                        maxLines = 2
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .flatGlassContainer(
                        resultPadding = 0.dp,
                        shape = ShapeDefaults.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .padding(8.dp),
            ) {
                GlassTonalButton(
                    onClick = {
                        component.sharePdf(showConfetti)
                    },
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    contentPadding = PaddingValues(
                        top = 8.dp,
                        bottom = 8.dp,
                        start = 12.dp,
                        end = 20.dp
                    ),
                    shape = ShapeDefaults.top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                        contentDescription = stringResource(R.string.share_as_pdf)
                    )
                    Spacer(Modifier.width(8.dp))
                    AutoSizeText(
                        text = stringResource(id = R.string.share_as_pdf),
                        maxLines = 2
                    )
                }
                Spacer(Modifier.height(4.dp))
                GlassTonalButton(
                    onClick = {
                        savePdfLauncher.make(component.generatePdfFilename())
                    },
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    contentPadding = PaddingValues(
                        top = 8.dp,
                        bottom = 8.dp,
                        start = 16.dp,
                        end = 20.dp
                    ),
                    shape = ShapeDefaults.bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf,
                        contentDescription = stringResource(R.string.save_as_pdf)
                    )
                    Spacer(Modifier.width(8.dp))
                    AutoSizeText(
                        text = stringResource(id = R.string.save_as_pdf),
                        maxLines = 2
                    )
                }
            }
        },
        buttons = {
            BottomButtonsBlock(
                isNoData = component.uris.isEmpty(),
                onSecondaryButtonClick = documentScanner::scan,
                secondaryButtonIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDocumentScanner,
                secondaryButtonText = stringResource(R.string.start_scanning),
                onPrimaryButtonClick = {
                    showExportSheet = true
                },
                onPrimaryButtonLongClick = {
                    showExportSheet = true
                },
                actions = {
                    ShareButton(
                        enabled = component.uris.isNotEmpty(),
                        onShare = {
                            component.shareBitmaps(showConfetti)
                        }
                    )
                }
            )
        },
        canShowScreenData = component.uris.isNotEmpty()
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
            saveBitmaps(saveLocation.uri)
        },
        onShare = {
            showExportSheet = false
            component.shareBitmaps(showConfetti)
        },
        saveEnabled = !component.isSaving,
        shareEnabled = !component.isSaving,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving
    )

}