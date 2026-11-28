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

package com.t8rin.imagetoolbox.feature.image_stitch.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.ImagePreviewBox
import com.shifenmiao.common.ui.ImageWorkspace
import com.shifenmiao.common.ui.ImageWorkspaceTab
import com.shifenmiao.common.ui.rememberImageWorkspaceState
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.feature.image_stitch.R as StitchR
import com.t8rin.imagetoolbox.feature.image_stitch.domain.StitchMode
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.ImageFadingEdgesSelector
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.ImageScaleSelector
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.SpacingSelector
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.StitchAlignmentSelector
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.StitchModeSelector
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.StitchStartPreset
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.components.StitchStartScreen
import com.t8rin.imagetoolbox.feature.image_stitch.presentation.screenLogic.ImageStitchingComponent
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.buttons.ShareButton
import com.wanbaohe.core.ui.widget.buttons.ZoomButton
import com.wanbaohe.core.ui.widget.controls.ImageReorderCarousel
import com.wanbaohe.core.ui.widget.controls.ScaleSmallImagesToLargeToggle
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceRowSwitch
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import kotlin.math.roundToInt

@Composable
fun ImageStitchingContent(
    component: ImageStitchingComponent
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    AutoContentBasedColors(component.previewBitmap)

    val workspaceState = rememberImageWorkspaceState(isPanelExpandedInitial = true)
    val immersiveModeState = rememberImmersiveModeState()

    val imagePicker = rememberImagePicker(onSuccess = component::updateUris)
    val addImagesImagePicker = rememberImagePicker(onSuccess = component::addUrisToEnd)

    var selectedStartPreset by rememberSaveable { mutableStateOf(StitchStartPreset.LONG_SCREENSHOT) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf(listOf<Uri>()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val uris = component.uris.orEmpty()
    val hasSelectedImages = uris.isNotEmpty()
    // Do not require previewBitmap != null so export still works when previews are disabled
    val canExport = uris.size >= 2 && !component.isSaving

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false }
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate
    )

    val exportConfig = ImageExportConfig(
        format = component.imageInfo.imageFormat,
        quality = component.imageInfo.quality.qualityValue,
    )
    val scaledWidth = (component.imageSize.width * component.imageScale).roundToInt().takeIf { it > 0 }
    val scaledHeight = (component.imageSize.height * component.imageScale).roundToInt().takeIf { it > 0 }

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = scaledWidth,
            height = scaledHeight,
        ),
        estimateBitmap = component.previewBitmap,
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = component::updateExportConfig,
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmaps(
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmap(showConfetti)
        },
        saveEnabled = canExport,
        shareEnabled = canExport,
        content = {
            ImageExportSection(title = stringResource(StitchR.string.stitch_export_scale)) {
                ImageScaleSelector(
                    modifier = Modifier.fillMaxWidth(),
                    value = component.imageScale,
                    onValueChange = component::updateImageScale,
                    approximateImageSize = component.imageSize,
                )
            }
        },
    )

    ImageWorkspace(
        title = stringResource(R.string.image_stitching),
        onGoBack = component.onGoBack,
        state = workspaceState,
        immersiveModeState = immersiveModeState,
        hasSelectedImages = hasSelectedImages,
        haveChanges = component.haveChanges,
        isSaving = component.isSaving,
        isImageLoading = false,
        done = component.done,
        left = uris.size,
        imageFormat = component.imageInfo.imageFormat,
        picker = Picker.Multiple,
        panelTabHeight = 230.dp,
        onPickImages = component::updateUris,
        onSave = { uri ->
            if (uris.size < 2) {
                AppToastHost.showToast(StitchR.string.stitch_need_more_images)
            } else if (uri != null) {
                component.saveBitmaps(
                    oneTimeSaveLocationUri = uri,
                    onComplete = component::parseSaveResult,
                )
            } else {
                showExportSheet = true
            }
        },
        onCancelSaving = component::cancelSaving,
        topBarActions = if (!hasSelectedImages) {
            null
        } else {
            {
                ShareButton(
                    enabled = canExport,
                    onShare = { component.shareBitmap(showConfetti) },
                    onCopy = { component.cacheCurrentImage(Clipboard::copy) },
                    onEdit = { component.cacheCurrentImage { editSheetData = listOf(it) } },
                )
                ZoomButton(
                    onClick = { showZoomSheet = true },
                    visible = component.previewBitmap != null,
                )
            }
        },
        emptyPlaceholder = {
            StitchStartScreen(
                selectedPreset = selectedStartPreset,
                onSelect = { selectedStartPreset = it },
                onStart = { preset ->
                    component.applyStartPreset(preset.mode, preset.autoDedup)
                    imagePicker.pickImage()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 80.dp),
            )
        },
        canvas = { contentPadding ->
            val safeBitmap = rememberSafeImageBitmap(component.previewBitmap)
            val isLongVertical = component.combiningParams.stitchMode == StitchMode.Vertical &&
                safeBitmap != null &&
                safeBitmap.height > safeBitmap.width * 1.4f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                if (isLongVertical && safeBitmap != null) {
                    // Long screenshots scroll naturally inside the canvas so users can inspect every seam
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { immersiveModeState.toggle() },
                            )
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            bitmap = safeBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                } else {
                    ImagePreviewBox(
                        imageBitmap = safeBitmap,
                        isLoading = false,
                        onClick = { immersiveModeState.toggle() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (component.isImageLoading) {
                    EnhancedLoadingIndicator()
                }

                // Smart suggestion banner when same-width screenshots are detected
                val showDedupBanner = component.hasMatchingWidths &&
                    !component.combiningParams.autoDedupOverlap &&
                    !component.dismissedDedupBanner &&
                    uris.size >= 2

                AnimatedVisibility(
                    visible = showDedupBanner || uris.size == 1,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    GlassSurface(
                        style = GlassStyle.Medium,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (uris.size == 1) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(StitchR.string.stitch_need_more_images),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                EnhancedChip(
                                    selected = true,
                                    onClick = addImagesImagePicker::pickImage,
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    label = { Text(stringResource(R.string.add_image)) },
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(StitchR.string.stitch_dedup_banner),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                EnhancedChip(
                                    selected = true,
                                    onClick = { component.toggleAutoDedupOverlap(true) },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    label = { Text(stringResource(StitchR.string.stitch_dedup_banner_action)) },
                                )
                                IconButton(
                                    onClick = component::dismissDedupBanner,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.close),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        operationTabs = listOf(
            ImageWorkspaceTab(
                title = stringResource(StitchR.string.stitch_tab_layout),
                icon = Icons.Outlined.GridView,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StitchModeSelector(
                        value = component.combiningParams.stitchMode,
                        onValueChange = component::setStitchMode,
                    )
                    AnimatedVisibility(
                        visible = component.combiningParams.stitchMode == StitchMode.Vertical && uris.size >= 2,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PreferenceRowSwitch(
                                title = stringResource(StitchR.string.stitch_auto_dedup),
                                subtitle = stringResource(StitchR.string.stitch_auto_dedup_sub),
                                checked = component.combiningParams.autoDedupOverlap,
                                onClick = component::toggleAutoDedupOverlap,
                                startIcon = Icons.Outlined.AutoAwesome,
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = Color.Unspecified,
                                shape = ShapeDefaults.extraLarge,
                            )
                            AnimatedVisibility(
                                visible = component.combiningParams.autoDedupOverlap && uris.size >= 2,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                SeamAdjustmentsCard(
                                    seamCount = uris.size - 1,
                                    adjustments = component.combiningParams.seamAdjustments,
                                    onAdjust = component::updateSeamAdjustment,
                                    onReset = component::resetSeamAdjustments,
                                )
                            }
                        }
                    }
                }
            },
            ImageWorkspaceTab(
                title = stringResource(StitchR.string.stitch_tab_style),
                icon = Icons.Outlined.Palette,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!component.combiningParams.autoDedupOverlap) {
                        SpacingSelector(
                            value = component.combiningParams.spacing,
                            onValueChange = component::updateImageSpacing,
                        )
                        AnimatedVisibility(
                            visible = component.combiningParams.spacing < 0,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            ImageFadingEdgesSelector(
                                value = component.combiningParams.fadingEdgesMode,
                                onValueChange = component::setFadingEdgesMode,
                            )
                        }
                    }
                    ScaleSmallImagesToLargeToggle(
                        checked = component.combiningParams.scaleSmallImagesToLarge,
                        onCheckedChange = component::toggleScaleSmallImagesToLarge,
                    )
                    AnimatedVisibility(
                        visible = !component.combiningParams.scaleSmallImagesToLarge,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        StitchAlignmentSelector(
                            value = component.combiningParams.alignment,
                            onValueChange = component::setStitchAlignment,
                        )
                    }
                    ColorRowSelector(
                        value = Color(component.combiningParams.backgroundColor),
                        onValueChange = { component.updateBackgroundSelector(it.toArgb()) },
                    )
                }
            },
            ImageWorkspaceTab(
                title = stringResource(StitchR.string.stitch_tab_images, uris.size),
                icon = Icons.Outlined.Collections,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    ImageReorderCarousel(
                        images = component.uris,
                        onReorder = component::updateUris,
                        onNeedToAddImage = addImagesImagePicker::pickImage,
                        onNeedToRemoveImageAt = component::removeImageAt,
                        onNavigate = component.onNavigate,
                    )
                }
            },
        ),
    )
}

@Composable
private fun SeamAdjustmentsCard(
    seamCount: Int,
    adjustments: List<Int>,
    onAdjust: (Int, Int) -> Unit,
    onReset: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        shape = ShapeDefaults.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (adjustments.any { it != 0 }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassTextButton(onClick = onReset) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(StitchR.string.stitch_seam_reset),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            for (i in 0 until seamCount) {
                val delta = adjustments.getOrNull(i) ?: 0
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(StitchR.string.stitch_seam_title, i + 1),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (delta >= 0) "+${delta}px" else "${delta}px",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    EnhancedSlider(
                        value = delta.toFloat(),
                        onValueChange = { onAdjust(i, it.roundToInt()) },
                        valueRange = -160f..160f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
