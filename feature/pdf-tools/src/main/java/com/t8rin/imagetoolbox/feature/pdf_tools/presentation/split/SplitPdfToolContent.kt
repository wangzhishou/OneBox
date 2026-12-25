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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.split

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.data.coil.PdfImageRequest
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFrames
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.SelectAll
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZip
import com.t8rin.imagetoolbox.feature.pdf_tools.R as PdfToolsR
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.BasePdfToolContent
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.PdfPreviewItem
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.split.screenLogic.SplitPdfToolComponent
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberPdfPages
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.widget.controls.page.PageSelectionItem
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.image.ImagesPreviewWithSelection
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.container
import kotlin.math.roundToInt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf

@Composable
fun SplitPdfToolContent(
    component: SplitPdfToolComponent
) {
    val pagesCount by rememberPdfPages(component.uri)
    val selectedPagesSize = component.pages?.size ?: 0
    val isPortrait by isPortraitOrientationAsState()
    val isIntervalMode = component.splitMode == SplitPdfToolComponent.SplitMode.ByInterval
    val maxInterval = pagesCount.coerceAtLeast(1)
    val effectivePagesPerFile = component.effectivePagesPerFile

    LaunchedEffect(pagesCount) {
        component.updatePagesCount(pagesCount)
    }

    val outputFileCount = remember(pagesCount, effectivePagesPerFile) {
        if (pagesCount <= 0) 0
        else (pagesCount + effectivePagesPerFile - 1) / effectivePagesPerFile
    }
    val quickPresets = remember(maxInterval) {
        listOf(1, 5, 10, 20, 50).filter { it <= maxInterval }
    }
    val splitModes = remember { SplitPdfToolComponent.SplitMode.entries }

    var trigger by remember { mutableIntStateOf(0) }

    BasePdfToolContent(
        component = component,
        contentPicker = rememberFilePicker(
            mimeType = MimeType.Pdf,
            onSuccess = component::setUri
        ),
        isPickedAlready = component.initialUri != null,
        canShowScreenData = component.uri != null,
        title = stringResource(R.string.split_pdf),
        shareDialogTitle = if (isIntervalMode) "ZIP" else "PDF",
        shareDialogIcon = if (isIntervalMode) {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineZip
        } else {
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf
        },
        topAppBarPersistentActions = {
            if (!isIntervalMode) {
                AnimatedVisibility(
                    visible = selectedPagesSize != pagesCount,
                    enter = fadeIn() + scaleIn() + expandHorizontally(),
                    exit = fadeOut() + scaleOut() + shrinkHorizontally()
                ) {
                    EnhancedIconButton(
                        onClick = {
                            component.updatePages(List(pagesCount) { it })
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
            }
        },
        canSave = if (isIntervalMode) {
            pagesCount > 1
        } else {
            !component.pages.isNullOrEmpty()
        },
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
                    imageFrames = remember(component.pages) {
                        ImageFrames.ManualSelection(
                            component.pages.orEmpty().map { it + 1 }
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
        placeImagePreview = !isIntervalMode,
        showImagePreviewAsStickyHeader = false,
        controls = {
            component.uri?.let {
                PdfPreviewItem(
                    uri = it,
                    onRemove = { component.setUri(null) }
                )
                Spacer(Modifier.height(16.dp))
            }

            GlassSegmentedButtonRow(
                options = splitModes,
                selectedOption = component.splitMode,
                onOptionSelected = component::updateSplitMode,
                modifier = Modifier.fillMaxWidth(),
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { mode ->
                    val labelRes = when (mode) {
                        SplitPdfToolComponent.SplitMode.Manual -> PdfToolsR.string.pdf_split_mode_manual
                        SplitPdfToolComponent.SplitMode.ByInterval -> PdfToolsR.string.pdf_split_mode_interval
                    }
                    Text(
                        text = stringResource(labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            )

            Spacer(Modifier.height(16.dp))

            if (isIntervalMode) {
                EnhancedSliderItem(
                    value = effectivePagesPerFile,
                    title = stringResource(PdfToolsR.string.pdf_split_pages_per_file),
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContentCut,
                    valueRange = 1f..maxInterval.coerceAtLeast(2).toFloat(),
                    steps = if (maxInterval in 2..100) maxInterval - 2 else 0,
                    internalStateTransformation = { it.roundToInt().coerceIn(1, maxInterval) },
                    onValueChange = {
                        component.updatePagesPerFile(it.roundToInt().coerceIn(1, maxInterval))
                    },
                    enabled = maxInterval > 1,
                    additionalContent = {
                        if (quickPresets.size > 1) {
                            FlexBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                config = {
                                    wrap(FlexWrap.Wrap)
                                    columnGap(8.dp)
                                    rowGap(6.dp)
                                }
                            ) {
                                quickPresets.forEach { preset ->
                                    GlassFilterChip(
                                        selected = effectivePagesPerFile == preset,
                                        onClick = { component.updatePagesPerFile(preset) },
                                        glassBorderWidth = 0.dp,
                                        label = {
                                            Text(text = preset.toString())
                                        }
                                    )
                                }
                            }
                        }

                        if (pagesCount > 0) {
                            Text(
                                text = if (pagesCount == 1) {
                                    stringResource(PdfToolsR.string.pdf_split_single_page_hint)
                                } else {
                                    stringResource(
                                        PdfToolsR.string.pdf_split_interval_summary,
                                        pagesCount,
                                        outputFileCount
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                            )
                        }
                    }
                )
            } else {
                PageSelectionItem(
                    value = component.pages,
                    onValueChange = {
                        component.updatePages(it)
                        trigger++
                    },
                    pageCount = pagesCount
                )
            }
        },
        onFilledPassword = { component.setUri(component.uri) }
    )
}
