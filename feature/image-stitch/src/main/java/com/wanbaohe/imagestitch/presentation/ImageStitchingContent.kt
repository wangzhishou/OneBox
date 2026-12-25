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

package com.wanbaohe.imagestitch.presentation

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImagePreviewBox
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.R as StageRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineColorTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLineWeight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStraighten
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTexture
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.controls.ImageReorderCarousel
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.export.ImageExportSection
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.imagestitch.R as StitchR
import com.wanbaohe.imagestitch.domain.StitchAlignment
import com.wanbaohe.imagestitch.domain.StitchMode
import com.wanbaohe.imagestitch.domain.StitchSeamStyle
import com.wanbaohe.imagestitch.presentation.audio.StitchSoundCue
import com.wanbaohe.imagestitch.presentation.audio.StitchStageSound
import com.wanbaohe.imagestitch.presentation.components.ImageFadingEdgesSelector
import com.wanbaohe.imagestitch.presentation.components.ImageScaleSelector
import com.wanbaohe.imagestitch.presentation.components.StitchRollStage
import com.wanbaohe.imagestitch.presentation.components.StitchStartPreset
import com.wanbaohe.imagestitch.presentation.components.StitchStartScreen
import com.wanbaohe.imagestitch.presentation.components.stitchSeamStyleLabel
import com.wanbaohe.imagestitch.presentation.screenLogic.ImageStitchingComponent
import kotlin.math.roundToInt

private const val PANEL_LAYOUT = "layout"
private const val PANEL_STYLE = "style"
private const val PANEL_IMAGES = "images"

@Composable
fun ImageStitchingContent(
    component: ImageStitchingComponent,
) {
    val context = LocalContext.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        StitchStageSound.acquire()
        onDispose { StitchStageSound.release() }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                StitchStageSound.stopAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scheme = MaterialTheme.colorScheme
    val seamBandArgb = scheme.surfaceContainer.toArgb()
    val seamHoleArgb = scheme.onSurfaceVariant.toArgb()
    val seamLineArgb = scheme.primary.toArgb()
    LaunchedEffect(seamBandArgb, seamHoleArgb, seamLineArgb) {
        component.updateSeamColors(
            band = seamBandArgb,
            hole = seamHoleArgb,
            line = seamLineArgb,
        )
    }

    val imagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::updateUris)
    val addImagesImagePicker = rememberImagePicker(picker = Picker.Multiple, onSuccess = component::addUrisToEnd)

    var selectedStartPreset by rememberSaveable { mutableStateOf(StitchStartPreset.LONG_SCREENSHOT) }
    var activePanelTab by rememberSaveable { mutableStateOf<String?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val uris = component.uris.orEmpty()
    val hasSelectedImages = uris.isNotEmpty()
    val canExport = uris.size >= 2 && !component.isSaving

    val onBack: () -> Unit = {
        when {
            hasSelectedImages && activePanelTab != null -> activePanelTab = null
            hasSelectedImages && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = uris.size,
        onCancelLoading = component::cancelSaving,
    )

    ZoomModalSheet(
        data = component.previewBitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    val exportConfig = imageExportConfigOf(
        format = component.imageInfo.imageFormat,
        quality = component.imageInfo.quality,
    )
    val exportSize = component.effectiveExportSize
    val exportW = exportSize.width.takeIf { it > 0 }
    val exportH = exportSize.height.takeIf { it > 0 }

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
            width = exportW,
            height = exportH,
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
                onComplete = { result ->
                    component.parseSaveResult(result)
                    if (result is SaveResult.Success) {
                        StitchStageSound.play(StitchSoundCue.EXPORT_SUCCESS)
                    }
                },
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

    val soundOn = StitchStageSound.soundEnabled

    BaseScreen(
        title = {
            Text(
                text = stringResource(CoreRes.string.image_stitching),
                style = MaterialTheme.typography.titleLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        immersiveModeState = immersiveModeState,
        isShowDefaultActions = false,
        actions = {
            GlassIconButton(
                onClick = {
                    val next = !StitchStageSound.soundEnabled
                    StitchStageSound.soundEnabled = next
                    if (next) StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                },
            ) {
                Icon(
                    imageVector = if (soundOn) CoreIcons.Outlined.LineVolumeUp else CoreIcons.Outlined.LineVolumeOff,
                    contentDescription = stringResource(StageRes.string.stitch_stage_sound_toggle),
                )
            }
            GlassIconButton(
                onClick = { component.onNavigate(Screen.ThemeSettings) },
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineColorTools,
                    contentDescription = stringResource(StageRes.string.stitch_stage_theme),
                )
            }
            if (hasSelectedImages) {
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
                            leadingIcon = { Icon(CoreIcons.Outlined.LineShare, contentDescription = null) },
                            enabled = canExport,
                            onClick = {
                                showMoreMenu = false
                                component.shareBitmap(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = { Icon(CoreIcons.Outlined.LineCopy, contentDescription = null) },
                            enabled = canExport,
                            onClick = {
                                showMoreMenu = false
                                component.cacheCurrentImage(Clipboard::copy)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = { Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null) },
                            enabled = canExport,
                            onClick = {
                                showMoreMenu = false
                                component.cacheCurrentImage { editSheetData = listOf(it) }
                            },
                        )
                    }
                }
            }
        },
        content = {
            if (!hasSelectedImages) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    StitchStartScreen(
                        selectedPreset = selectedStartPreset,
                        onSelect = { selectedStartPreset = it },
                        onStart = { preset ->
                            component.applyStartPreset(preset.mode, preset.autoDedup)
                            imagePicker.pickImage()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                val isAutoDedup = component.combiningParams.isAutoDedupActive()
                val showDedupBanner = component.hasMatchingWidths &&
                    !component.combiningParams.autoDedupOverlap &&
                    !component.dismissedDedupBanner &&
                    uris.size >= 2

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val isWideLandscape = maxWidth >= 640.dp && maxWidth > maxHeight
                    val railWidth = if (maxWidth >= 960.dp) 320.dp else 290.dp

                    val onCanvasTap: () -> Unit = {
                        if (activePanelTab != null) {
                            activePanelTab = null
                        } else {
                            immersiveModeState.toggle()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            if (immersiveModeState.isUiVisible) {
                                StitchNameplate(
                                    component = component,
                                    count = uris.size,
                                    widthPx = exportW ?: 0,
                                    heightPx = exportH ?: 0,
                                    sizeBytes = component.imageByteSize,
                                    onAddImages = addImagesImagePicker::pickImage,
                                    onZoom = { showZoomSheet = true },
                                    onImmersive = { immersiveModeState.toggle() },
                                )
                                if (showDedupBanner || uris.size == 1) {
                                    StitchTopNotice(
                                        singleImage = uris.size == 1,
                                        onAutoDedup = { component.toggleAutoDedupOverlap(true) },
                                        onDismissDedup = component::dismissDedupBanner,
                                        onAddImages = addImagesImagePicker::pickImage,
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isAutoDedup) {
                                    StitchDedupPreview(
                                        component = component,
                                        onCanvasTap = onCanvasTap,
                                    )
                                } else {
                                    StitchRollStage(
                                        component = component,
                                        onCanvasTap = onCanvasTap,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                if (component.isImageLoading && isAutoDedup) {
                                    EnhancedLoadingIndicator()
                                }

                                if (immersiveModeState.isImmersive) {
                                    GlassIconButton(
                                        onClick = { immersiveModeState.exitImmersive() },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.LineKeyboardArrowUp,
                                            contentDescription = stringResource(StageRes.string.stitch_stage_show_controls),
                                        )
                                    }
                                }
                            }

                            if (!isWideLandscape && immersiveModeState.isUiVisible) {
                                StitchPortraitDock(
                                    component = component,
                                    uris = uris,
                                    activeTab = activePanelTab,
                                    onTabChange = { activePanelTab = it },
                                    canExport = canExport,
                                    onExport = { showExportSheet = true },
                                    onAddImages = addImagesImagePicker::pickImage,
                                    navigationBarsPadding = false,
                                )
                            }
                        }

                        if (isWideLandscape && immersiveModeState.isUiVisible) {
                            GlassSurface(
                                style = GlassStyle.Thin,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .width(railWidth)
                                    .fillMaxHeight()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                StitchRailControls(
                                    component = component,
                                    canExport = canExport,
                                    onExport = { showExportSheet = true },
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun StitchNameplate(
    component: ImageStitchingComponent,
    count: Int,
    widthPx: Int,
    heightPx: Int,
    sizeBytes: Int?,
    onAddImages: () -> Unit,
    onZoom: () -> Unit,
    onImmersive: () -> Unit,
) {
    val context = LocalContext.current
    GlassSurface(
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        StageRes.string.stitch_stage_badge_format,
                        count,
                        widthPx,
                        heightPx,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("stitch_size_badge"),
                )
                val sizeText = sizeBytes?.takeIf { it > 0 }?.let {
                    Formatter.formatShortFileSize(context, it.toLong())
                } ?: "…"
                val hint = if (maxOf(widthPx, heightPx) > 8192) {
                    " · " + stringResource(StageRes.string.stitch_stage_big_hint)
                } else ""
                Text(
                    text = stringResource(StageRes.string.stitch_stage_est_size, sizeText) + hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (maxOf(widthPx, heightPx) > 8192) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(onClick = onAddImages, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = CoreIcons.Outlined.AddPhotoAlt,
                    contentDescription = stringResource(CoreRes.string.add_image),
                    modifier = Modifier.size(18.dp),
                )
            }
            GlassIconButton(
                onClick = onZoom,
                enabled = component.previewBitmap != null,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineZoomIn,
                    contentDescription = stringResource(CoreRes.string.zoom),
                    modifier = Modifier.size(18.dp),
                )
            }
            GlassIconButton(onClick = onImmersive, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineFullscreen,
                    contentDescription = stringResource(StageRes.string.stitch_stage_immersive),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun StitchTopNotice(
    singleImage: Boolean,
    onAutoDedup: () -> Unit,
    onDismissDedup: () -> Unit,
    onAddImages: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        shape = ThemeCorners(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (singleImage) {
                Text(
                    text = stringResource(StitchR.string.stitch_need_more_images),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                GlassTextButton(onClick = onAddImages) {
                    Text(stringResource(CoreRes.string.add_image), style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Icon(
                    imageVector = CoreIcons.Outlined.LineMagic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(StitchR.string.stitch_dedup_banner),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                GlassTextButton(onClick = onAutoDedup) {
                    Text(stringResource(StitchR.string.stitch_dedup_banner_action), style = MaterialTheme.typography.labelMedium)
                }
                GlassIconButton(onClick = onDismissDedup, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineClose,
                        contentDescription = stringResource(CoreRes.string.close),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchDedupPreview(
    component: ImageStitchingComponent,
    onCanvasTap: () -> Unit,
) {
    val safeBitmap = rememberSafeImageBitmap(component.previewBitmap)
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(StageRes.string.stitch_stage_dedup_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (safeBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Image(
                        bitmap = safeBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius)),
                    )
                }
            } else {
                EnhancedLoadingIndicator()
            }
        }
    }
}

@Composable
private fun StitchPortraitDock(
    component: ImageStitchingComponent,
    uris: List<Uri>,
    activeTab: String?,
    onTabChange: (String?) -> Unit,
    canExport: Boolean,
    onExport: () -> Unit,
    onAddImages: () -> Unit,
    navigationBarsPadding: Boolean,
) {
    GlassSurface(
        style = GlassStyle.Regular,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (navigationBarsPadding) Modifier.navigationBarsPadding() else Modifier)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AnimatedVisibility(
                visible = activeTab != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                ) {
                    when (activeTab) {
                        PANEL_LAYOUT -> StitchLayoutControls(component = component)
                        PANEL_STYLE -> StitchStyleControls(component = component, showSeamRow = false)
                        PANEL_IMAGES -> ImageReorderCarousel(
                            images = component.uris,
                            onReorder = component::updateUris,
                            onNeedToAddImage = onAddImages,
                            onNeedToRemoveImageAt = component::removeImageAt,
                            onNavigate = component.onNavigate,
                        )
                    }
                }
            }

            if (!component.combiningParams.isAutoDedupActive()) {
                SeamStyleRow(component = component)
                SpacingRow(component = component)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                GlassFilterChip(
                    selected = activeTab == PANEL_LAYOUT,
                    onClick = { onTabChange(if (activeTab == PANEL_LAYOUT) null else PANEL_LAYOUT) },
                    label = { Text(stringResource(StitchR.string.stitch_tab_layout), maxLines = 1) },
                    style = GlassStyle.Thin,
                )
                GlassFilterChip(
                    selected = activeTab == PANEL_STYLE,
                    onClick = { onTabChange(if (activeTab == PANEL_STYLE) null else PANEL_STYLE) },
                    label = { Text(stringResource(StitchR.string.stitch_tab_style), maxLines = 1) },
                    style = GlassStyle.Thin,
                )
                GlassFilterChip(
                    selected = activeTab == PANEL_IMAGES,
                    onClick = { onTabChange(if (activeTab == PANEL_IMAGES) null else PANEL_IMAGES) },
                    label = {
                        Text(
                            stringResource(StitchR.string.stitch_tab_images, uris.size),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    style = GlassStyle.Thin,
                )
                }
                SoundEffectOnInteraction(enabled = false) {
                    OneBoxPillButton(
                        text = stringResource(CoreRes.string.save),
                        onClick = {
                            StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                            onExport()
                        },
                        enabled = canExport,
                        modifier = Modifier
                            .testTag("stitch_export_button"),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        textStyle = MaterialTheme.typography.titleSmall,
                        glassStyle = GlassStyle.Regular,
                        leadingIcon = {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineSave,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchRailControls(
    component: ImageStitchingComponent,
    canExport: Boolean,
    onExport: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(StitchR.string.stitch_tab_layout),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            StitchLayoutControls(component = component)

            if (!component.combiningParams.isAutoDedupActive()) {
                Text(
                    text = stringResource(StageRes.string.stitch_stage_seam_style_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                SeamStyleRow(component = component)
                SpacingRow(component = component)
            }

            Text(
                text = stringResource(StitchR.string.stitch_tab_style),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp),
            )
            StitchStyleControls(component = component, showSeamRow = false)
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            SoundEffectOnInteraction(enabled = false) {
                OneBoxPillButton(
                    text = stringResource(CoreRes.string.save),
                    onClick = {
                        StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                        onExport()
                    },
                    enabled = canExport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stitch_export_button"),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    textStyle = MaterialTheme.typography.titleSmall,
                    glassStyle = GlassStyle.Regular,
                    leadingIcon = {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineSave,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SeamStyleRow(component: ImageStitchingComponent) {
    val current = component.combiningParams.seamStyle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StitchSeamStyle.entries.forEach { style ->
            SoundEffectOnInteraction(enabled = false) {
                GlassFilterChip(
                    selected = current == style,
                    onClick = {
                        component.setSeamStyle(style)
                        StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = when (style) {
                                StitchSeamStyle.SEAMLESS -> CoreIcons.Outlined.LineStraighten
                                StitchSeamStyle.BREATHING -> CoreIcons.Outlined.LineTexture
                                StitchSeamStyle.FILM -> CoreIcons.Outlined.LineMovie
                                StitchSeamStyle.LINE -> CoreIcons.Outlined.LineLineWeight
                            },
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = {
                        Text(
                            text = stitchSeamStyleLabel(style),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    style = GlassStyle.Thin,
                    modifier = Modifier.testTag("stitch_style_chip_${style.name}"),
                )
            }
        }
    }
}

@Composable
private fun SpacingRow(component: ImageStitchingComponent) {
    val spacing = component.combiningParams.spacing
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(CoreRes.string.spacing),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SoundEffectOnInteraction(enabled = false) {
                EnhancedSlider(
                    value = spacing.toFloat(),
                    onValueChange = { component.updateImageSpacing(it.roundToInt()) },
                    valueRange = -256f..256f,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = "${spacing}px",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(min = 46.dp),
            )
        }
        if (spacing < 0 && component.combiningParams.seamStyle == StitchSeamStyle.BREATHING) {
            ImageFadingEdgesSelector(
                value = component.combiningParams.fadingEdgesMode,
                onValueChange = component::setFadingEdgesMode,
            )
        }
    }
}

@Composable
private fun StitchLayoutControls(component: ImageStitchingComponent) {
    val mode = component.combiningParams.stitchMode
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassFilterChip(
                selected = mode == StitchMode.Vertical,
                onClick = {
                    component.setStitchMode(StitchMode.Vertical)
                    StitchStageSound.play(StitchSoundCue.PAPER_FLIP)
                },
                label = { Text(stringResource(CoreRes.string.vertical), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = mode == StitchMode.Horizontal,
                onClick = {
                    component.setStitchMode(StitchMode.Horizontal)
                    StitchStageSound.play(StitchSoundCue.PAPER_FLIP)
                },
                label = { Text(stringResource(CoreRes.string.horizontal), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = mode is StitchMode.Grid.Vertical,
                onClick = {
                    component.setStitchMode(StitchMode.Grid.Vertical())
                    StitchStageSound.play(StitchSoundCue.PAPER_FLIP)
                },
                label = { Text(stringResource(CoreRes.string.vertical_grid), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = mode is StitchMode.Grid.Horizontal,
                onClick = {
                    component.setStitchMode(StitchMode.Grid.Horizontal())
                    StitchStageSound.play(StitchSoundCue.PAPER_FLIP)
                },
                label = { Text(stringResource(CoreRes.string.horizontal_grid), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            if (mode == StitchMode.Vertical) {
                SoundEffectOnInteraction(enabled = false) {
                    GlassFilterChip(
                        selected = component.combiningParams.autoDedupOverlap,
                        onClick = {
                            component.toggleAutoDedupOverlap(!component.combiningParams.autoDedupOverlap)
                            StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineMagic,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        label = { Text(stringResource(StitchR.string.stitch_auto_dedup), maxLines = 1) },
                        style = GlassStyle.Thin,
                    )
                }
            }
        }

        if (mode is StitchMode.Grid.Horizontal || mode is StitchMode.Grid.Vertical) {
            val currentCount = mode.gridCellsCount()
            val countLabel = if (mode is StitchMode.Grid.Horizontal) {
                stringResource(CoreRes.string.rows_count)
            } else {
                stringResource(CoreRes.string.columns_count)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                (2..6).forEach { count ->
                    GlassFilterChip(
                        selected = currentCount == count,
                        onClick = {
                            val updated = if (mode is StitchMode.Grid.Horizontal) {
                                StitchMode.Grid.Horizontal(count)
                            } else {
                                StitchMode.Grid.Vertical(count)
                            }
                            component.setStitchMode(updated)
                        },
                        label = { Text(count.toString()) },
                        style = GlassStyle.Thin,
                    )
                }
            }
        }

        if (mode == StitchMode.Vertical && component.combiningParams.autoDedupOverlap && (component.uris?.size ?: 0) >= 2) {
            SeamAdjustmentsBlock(
                seamCount = component.uris?.size?.minus(1) ?: 0,
                adjustments = component.combiningParams.seamAdjustments,
                onAdjust = component::updateSeamAdjustment,
                onReset = component::resetSeamAdjustments,
            )
        }
    }
}

@Composable
private fun StitchStyleControls(
    component: ImageStitchingComponent,
    showSeamRow: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassFilterChip(
                selected = component.combiningParams.scaleSmallImagesToLarge,
                onClick = {
                    component.toggleScaleSmallImagesToLarge(!component.combiningParams.scaleSmallImagesToLarge)
                },
                label = { Text(stringResource(CoreRes.string.scale_small_images_to_large), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            if (!component.combiningParams.scaleSmallImagesToLarge) {
                StitchAlignment.entries.forEach { align ->
                    val alignRes = when (align) {
                        StitchAlignment.Start -> CoreRes.string.start
                        StitchAlignment.Center -> CoreRes.string.center
                        StitchAlignment.End -> CoreRes.string.end
                    }
                    GlassFilterChip(
                        selected = component.combiningParams.alignment == align,
                        onClick = { component.setStitchAlignment(align) },
                        label = { Text(stringResource(alignRes), maxLines = 1) },
                        style = GlassStyle.Thin,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val bg = component.combiningParams.backgroundColor
            GlassFilterChip(
                selected = bg == 0,
                onClick = { component.updateBackgroundSelector(0) },
                label = { Text(stringResource(StageRes.string.stitch_stage_bg_transparent), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            GlassFilterChip(
                selected = bg == Color.White.toArgb(),
                onClick = { component.updateBackgroundSelector(Color.White.toArgb()) },
                label = { Text(stringResource(StageRes.string.stitch_stage_bg_paper), maxLines = 1) },
                style = GlassStyle.Thin,
            )
            val themeBg = MaterialTheme.colorScheme.surfaceContainer.toArgb()
            GlassFilterChip(
                selected = bg == themeBg,
                onClick = { component.updateBackgroundSelector(themeBg) },
                label = { Text(stringResource(StageRes.string.stitch_stage_bg_theme), maxLines = 1) },
                style = GlassStyle.Thin,
            )
        }

        ColorRowSelector(
            value = Color(component.combiningParams.backgroundColor),
            onValueChange = { component.updateBackgroundSelector(it.toArgb()) },
        )
    }
}

@Composable
private fun SeamAdjustmentsBlock(
    seamCount: Int,
    adjustments: List<Int>,
    onAdjust: (Int, Int) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (adjustments.any { it != 0 }) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GlassTextButton(onClick = onReset) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineRestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(StitchR.string.stitch_seam_reset), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        for (i in 0 until seamCount) {
            val delta = adjustments.getOrNull(i) ?: 0
            Column {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(StitchR.string.stitch_seam_title, i + 1),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (delta >= 0) "+${delta}px" else "${delta}px",
                        style = MaterialTheme.typography.labelSmall,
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
