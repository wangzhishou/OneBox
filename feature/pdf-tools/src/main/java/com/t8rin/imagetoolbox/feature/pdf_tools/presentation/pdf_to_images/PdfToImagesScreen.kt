/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.pdf_to_images

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.t8rin.imagetoolbox.core.resources.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.data.coil.PdfImageRequest
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFrames
import com.t8rin.imagetoolbox.core.domain.image.model.Preset
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.SelectAll
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberPdfPages
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.controls.page.PageSelectionItem
import com.wanbaohe.core.ui.widget.controls.selection.PresetSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.image.ImagesPreviewWithSelection
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.container
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.BasePdfToolContent
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.PdfPreviewItem
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.pdf_to_images.screenLogic.ExtractPagesPdfToolComponent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage

@Composable
fun PdfToImagesScreen(component: ExtractPagesPdfToolComponent) {

    val pagesCount by rememberPdfPages(component.uri)
    val params = component.params
    val selectedPagesSize = params.pages?.size ?: 0
    val isPortrait by isPortraitOrientationAsState()

    var trigger by remember {
        mutableIntStateOf(0)
    }

    val savePdfToImages: (oneTimeSaveLocationUri: String?) -> Unit = {
        component.save(
            oneTimeSaveLocationUri = it
        )
    }
    var showExportSheet by rememberSaveable {
        mutableStateOf(false)
    }
    val saveLocation = rememberExportSaveLocationState()


    BasePdfToolContent(
        component = component,
        contentPicker = rememberFilePicker(
            mimeType = MimeType.Pdf,
            onSuccess = component::setUri
        ),
        isPickedAlready = component.initialUri != null,
        canShowScreenData = component.uri != null,
        title = stringResource(R.string.pdf_to_images),
        topAppBarPersistentActions = {
            AnimatedVisibility(
                visible = selectedPagesSize != pagesCount,
                enter = fadeIn() + scaleIn() + expandHorizontally(),
                exit = fadeOut() + scaleOut() + shrinkHorizontally()
            ) {
                EnhancedIconButton(
                    onClick = {
                        component.updatePages(
                            List(pagesCount) { it }
                        )
                        trigger++
                    }
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.SelectAll,
                        contentDescription = stringResource(R.string.ui_pdf_stage_select_all)
                    )
                }
            }
            AnimatedVisibility(
                modifier = Modifier
                    .padding(8.dp)
                    .container(
                        shape = ShapeDefaults.circle,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        resultPadding = 0.dp
                    ),
                visible = selectedPagesSize != 0
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    selectedPagesSize.takeIf { it != 0 }?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = selectedPagesSize.toString(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    EnhancedIconButton(
                        onClick = {
                            component.updatePages(emptyList())
                            trigger++
                        }
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                            contentDescription = stringResource(R.string.close)
                        )
                    }
                }
            }
        },
        canSave = !params.pages.isNullOrEmpty(),
        imagePreview = {
            key(trigger, pagesCount, component.uri) {
                ImagesPreviewWithSelection(
                    imageUris = remember(pagesCount, component.uri) {
                        List(pagesCount) {
                            PdfImageRequest(
                                data = component.uri,
                                pdfPage = it
                            )
                        }
                    },
                    imageFrames = remember(params.pages) {
                        ImageFrames.ManualSelection(
                            params.pages.orEmpty().map { it + 1 }
                        )
                    },
                    onFrameSelectionChange = { frames ->
                        component.updatePages(
                            frames.getFramePositions(pagesCount).map { it - 1 }
                        )
                    },
                    isPortrait = isPortrait,
                    isLoadingImages = false
                )
            }
        },
        placeImagePreview = true,
        controls = {
            component.uri?.let {
                PdfPreviewItem(
                    uri = it,
                    onRemove = {
                        component.setUri(null)
                    }
                )
                Spacer(Modifier.height(16.dp))
            }

            PageSelectionItem(
                value = params.pages,
                onValueChange = {
                    component.updatePages(it)
                    trigger++
                },
                pageCount = pagesCount
            )

            Spacer(Modifier.height(8.dp))
            PresetSelector(
                value = params.preset,
                includeTelegramOption = false,
                onValueChange = {
                    if (it is Preset.Percentage) {
                        component.selectPreset(it)
                    }
                }
            )
        },
        onFilledPassword = {
            component.setUri(component.uri)
        },
        onPrimaryButtonClick = { showExportSheet = true },
        onPrimaryButtonLongClick = { showExportSheet = true },
        shareDialogTitle = stringResource(R.string.image),
        shareDialogIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = imageExportConfigOf(
            format = component.imageInfo.imageFormat,
            quality = component.imageInfo.quality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = selectedPagesSize.coerceAtLeast(1),
        ),
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageInfo.imageFormat) {
                component.updateImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.imageInfo.quality) {
                component.setQuality(nextQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            savePdfToImages(saveLocation.uri)
        },
        onShare = {
            showExportSheet = false
            component.performSharing(
                onSuccess = AppToastHost::showConfetti,
                onFailure = AppToastHost::showFailureToast,
            )
        },
        saveEnabled = !component.isSaving && selectedPagesSize > 0,
        shareEnabled = !component.isSaving && selectedPagesSize > 0,
    )
}
