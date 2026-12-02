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

package com.wanbaohe.collagemaker.presentation

import android.content.pm.ActivityInfo
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.DrawableCompat
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.collages.Collage
import com.t8rin.collages.CollageTypeSelection
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.image.model.alphaContainedEntries
import com.t8rin.imagetoolbox.core.domain.model.DomainAspectRatio
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatLineSpacing
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoSizeSmall
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePinEnd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRoundedCorner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwipeVertical
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.collagemaker.presentation.screenLogic.CollageMakerComponent
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.dialogs.ResetDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSliderItem
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.image.AspectRatioSelector
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.modifier.flatGlassContainer
import com.wanbaohe.core.ui.widget.modifier.shimmer
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.other.LockScreenOrientation
import com.wanbaohe.core.ui.widget.preferences.PreferenceRowSwitch
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import kotlinx.coroutines.delay
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable
import kotlin.time.Duration.Companion.milliseconds

private const val TAB_LAYOUT = "layout"
private const val TAB_STYLE = "style"
private const val TAB_SETTINGS = "settings"

@Composable
fun CollageMakerContent(
    component: CollageMakerComponent,
) {
    LockScreenOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)

    val context = LocalComponentActivity.current
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()

    var isLoading by rememberSaveable { mutableStateOf(true) }
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_LAYOUT) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var resettingTrigger by rememberSaveable { mutableIntStateOf(0) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    LaunchedEffect(component.initialUris) {
        component.initialUris?.takeIf { it.isNotEmpty() }?.let {
            if (it.size in 1..10) {
                component.updateUris(it)
            } else {
                AppToastHost.showToast(
                    message = context.getString(CoreRes.string.pick_up_to_ten_images),
                    icon = CoreIcons.Outlined.LineAutoAwesomeMosaic,
                )
            }
        }
    }

    val imagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        if (uris.size in 1..10) {
            isLoading = true
            component.updateUris(uris)
        } else {
            AppToastHost.showToast(
                message = if (uris.size > 10) {
                    context.getString(CoreRes.string.pick_up_to_ten_images)
                } else {
                    context.getString(CoreRes.string.pick_at_least_two_images)
                },
                icon = CoreIcons.Outlined.LineAutoAwesomeMosaic,
            )
        }
    }

    val addPicker = rememberImagePicker { uri: Uri ->
        component.addImage(uri)
    }

    AutoFilePicker(
        onAutoPick = imagePicker::pickImage,
        isPickedAlready = !component.initialUris.isNullOrEmpty(),
    )

    val settings = LocalSettingsState.current
    LaunchedEffect(
        settings.isNightMode,
        settings.appColorTuple,
        settings.isDynamicColors,
    ) {
        delay(500.milliseconds)
        resettingTrigger++
    }

    LaunchedEffect(component.uris) {
        if (!component.uris.isNullOrEmpty()) {
            delay(200.milliseconds)
            isLoading = false
        }
    }

    val hasImages = !component.uris.isNullOrEmpty()

    val onBack: () -> Unit = {
        when {
            hasImages && activeBottomTab != null -> activeBottomTab = null
            hasImages && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_LAYOUT,
            label = stringResource(CoreRes.string.collage_type),
            icon = CoreIcons.Outlined.LineAutoAwesomeMosaic,
        ),
        GlassEditorTab(
            id = TAB_STYLE,
            label = stringResource(CoreRes.string.properties),
            icon = CoreIcons.Outlined.LineTune,
        ),
        GlassEditorTab(
            id = TAB_SETTINGS,
            label = stringResource(CoreRes.string.settings),
            icon = CoreIcons.Outlined.LineSettings,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.collage_maker),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasImages) {
                Box {
                    EnhancedIconButton(onClick = { showMoreMenu = true }) {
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
                            onClick = {
                                showMoreMenu = false
                                component.performSharing(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                component.cacheImage(Clipboard::copy)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                component.cacheImage { editSheetData = listOf(it) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.reset_image)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                showResetDialog = true
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (!hasImages) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (!component.isImageLoading) {
                    ImageNotPickedWidget(onPickImage = imagePicker::pickImage)
                }
            }
        } else {
            var tapIndex by remember { mutableIntStateOf(-1) }
            var showItemMenu by remember { mutableStateOf(false) }

            val singlePicker = rememberImagePicker { uri: Uri ->
                component.replaceImageAt(
                    index = tapIndex,
                    uri = uri,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            when {
                                showItemMenu -> showItemMenu = false
                                activeBottomTab != null -> activeBottomTab = null
                                else -> immersiveModeState.toggle()
                            }
                        },
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    AnimatedContent(
                        targetState = resettingTrigger,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "collageResetContent",
                    ) { trigger ->
                        key(trigger) {
                            Box(
                                modifier = Modifier
                                    .zoomable(rememberZoomState())
                                    .flatGlassContainer(
                                        shape = ShapeDefaults.extraSmall,
                                        resultPadding = 0.dp,
                                    )
                                    .shimmer(visible = isLoading),
                                contentAlignment = Alignment.Center,
                            ) {
                                Collage(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .clip(ShapeDefaults.extraSmall)
                                        .transparencyChecker(),
                                    images = component.uris ?: emptyList(),
                                    collageType = component.collageType,
                                    collageCreationTrigger = component.collageCreationTrigger,
                                    onCollageCreated = {
                                        component.updateCollageBitmap(it)
                                        isLoading = false
                                    },
                                    backgroundColor = component.backgroundColor,
                                    spacing = component.spacing,
                                    cornerRadius = component.cornerRadius,
                                    aspectRatio = component.aspectRatio.value,
                                    outputScaleRatio = component.outputScaleRatio,
                                    disableRotation = component.disableRotation,
                                    enableSnapToBorders = component.enableSnapToBorders,
                                    onImageTap = { index ->
                                        if (index >= 0) {
                                            tapIndex = index
                                            showItemMenu = true
                                        } else {
                                            showItemMenu = false
                                        }
                                    },
                                    handleDrawable = rememberHandleDrawable(),
                                )
                            }
                        }
                    }
                }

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
                        EnhancedIconButton(
                            onClick = imagePicker::pickImage,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                contentDescription = stringResource(CoreRes.string.pick_image_alt),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        if ((component.uris?.size ?: 0) < 10) {
                            EnhancedIconButton(
                                onClick = addPicker::pickImage,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineAddCircleOutline,
                                    contentDescription = stringResource(CoreRes.string.add),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        EnhancedIconButton(
                            onClick = { showResetDialog = true },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineRestartAlt,
                                contentDescription = stringResource(CoreRes.string.reset_image),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                BoxAnimatedVisibility(
                    visible = showItemMenu,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Row(
                        modifier = Modifier.flatGlassContainer(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = ShapeDefaults.large,
                            resultPadding = 0.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        EnhancedIconButton(
                            onClick = {
                                showItemMenu = false
                                singlePicker.pickImage()
                            },
                            enabled = tapIndex >= 0,
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineSwapHoriz,
                                contentDescription = stringResource(CoreRes.string.edit),
                            )
                        }
                        EnhancedIconButton(
                            onClick = {
                                showItemMenu = false
                                addPicker.pickImage()
                            },
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.Add,
                                contentDescription = stringResource(CoreRes.string.add),
                            )
                        }
                        EnhancedIconButton(
                            onClick = {
                                showItemMenu = false
                                component.removeImageAt(tapIndex)
                            },
                            enabled = tapIndex >= 0,
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.Delete,
                                contentDescription = stringResource(CoreRes.string.delete),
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
                    maxPanelHeight = 250.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = !component.isSaving,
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
                    panelContent = { tabId ->
                        when (tabId) {
                            TAB_LAYOUT -> CollageLayoutPanel(component = component)
                            TAB_STYLE -> CollageStylePanel(component = component)
                            TAB_SETTINGS -> CollageSettingsPanel(component = component)
                        }
                    },
                )
            }
        }
    }

    val supportedFormats = remember(component.backgroundColor.alpha) {
        if (component.backgroundColor.alpha != 1f) {
            ImageFormat.alphaContainedEntries
        } else {
            ImageFormat.entries
        }
    }
    val exportConfig = ImageExportConfig(
        format = component.imageFormat,
        quality = component.quality.qualityValue,
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = supportedFormats,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
        ),
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val currentQuality = component.quality
            val newQuality = when {
                updated.format is ImageFormat.Png.Lossy && currentQuality is Quality.PngLossy -> {
                    currentQuality.copy(compressionLevel = updated.quality)
                }
                (updated.format is ImageFormat.Tif || updated.format is ImageFormat.Tiff) &&
                    currentQuality is Quality.Tiff -> {
                    currentQuality.copy(compressionScheme = updated.quality)
                }
                else -> Quality.Base(updated.quality)
            }.coerceIn(updated.format)
            if (newQuality != currentQuality) {
                component.setQuality(newQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmap(
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.performSharing(showConfetti)
        },
        saveEnabled = !component.isSaving,
        shareEnabled = !component.isSaving,
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    ResetDialog(
        visible = showResetDialog,
        onDismiss = { showResetDialog = false },
        onReset = { resettingTrigger++ },
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving || component.isImageLoading,
        onCancelLoading = component::cancelSaving,
    )
}

@Composable
private fun CollageLayoutPanel(
    component: CollageMakerComponent,
) {
    val collageTypeLabel = stringResource(CoreRes.string.collage_type)
    val aspectRatioLabel = stringResource(CoreRes.string.aspect_ratio)
    val subTabs = remember(collageTypeLabel, aspectRatioLabel) {
        listOf(
            EditorPanelTab(id = "type", label = collageTypeLabel),
            EditorPanelTab(id = "aspect", label = aspectRatioLabel),
        )
    }

    EditorPagedPanel(
        tabs = subTabs,
        userScrollEnabled = false,
    ) { page ->
        when (page) {
            0 -> {
                val state = rememberLazyListState()
                CollageTypeSelection(
                    state = state,
                    imagesCount = component.uris?.size ?: 0,
                    value = component.collageType,
                    onValueChange = component::setCollageType,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .fadingEdges(state),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    shape = ShapeDefaults.small,
                    itemModifierFactory = { isSelected ->
                        Modifier
                            .flatGlassContainer(
                                resultPadding = 0.dp,
                                color = animateColorAsState(
                                    targetValue = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    label = "collageTypeItemColor",
                                ).value,
                                shape = ShapeDefaults.small,
                            )
                            .padding(8.dp)
                            .clip(ShapeDefaults.extremeSmall)
                    },
                )
            }

            else -> {
                AspectRatioSelector(
                    selectedAspectRatio = component.aspectRatio,
                    onAspectRatioChange = { aspect, _ ->
                        component.setAspectRatio(aspect)
                    },
                    unselectedCardColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    aspectRatios = remember {
                        DomainAspectRatio.defaultList - setOf(
                            DomainAspectRatio.Free,
                            DomainAspectRatio.Original,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun CollageStylePanel(
    component: CollageMakerComponent,
) {
    val spacingLabel = stringResource(CoreRes.string.spacing)
    val bgLabel = stringResource(CoreRes.string.background_color)
    val subTabs = remember(spacingLabel, bgLabel) {
        listOf(
            EditorPanelTab(id = "spacing", label = spacingLabel),
            EditorPanelTab(id = "background", label = bgLabel),
        )
    }

    EditorPagedPanel(
        tabs = subTabs,
        userScrollEnabled = false,
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (page) {
                0 -> {
                    EnhancedSliderItem(
                        modifier = Modifier.fillMaxWidth(),
                        value = component.spacing,
                        title = stringResource(CoreRes.string.spacing),
                        valueRange = 0f..50f,
                        internalStateTransformation = { it.roundToTwoDigits() },
                        onValueChange = component::setSpacing,
                        sliderModifier = Modifier.padding(
                            top = 12.dp,
                            start = 12.dp,
                            end = 12.dp,
                            bottom = 8.dp,
                        ),
                        icon = CoreIcons.Outlined.LineFormatLineSpacing,
                        shape = ShapeDefaults.extraLarge,
                    )
                    EnhancedSliderItem(
                        modifier = Modifier.fillMaxWidth(),
                        value = component.cornerRadius,
                        title = stringResource(CoreRes.string.corners),
                        valueRange = 0f..50f,
                        internalStateTransformation = { it.roundToTwoDigits() },
                        onValueChange = component::setCornerRadius,
                        sliderModifier = Modifier.padding(
                            top = 12.dp,
                            start = 12.dp,
                            end = 12.dp,
                            bottom = 8.dp,
                        ),
                        icon = CoreIcons.Outlined.LineRoundedCorner,
                        shape = ShapeDefaults.extraLarge,
                    )
                }

                else -> {
                    ColorRowSelector(
                        modifier = Modifier.fillMaxWidth(),
                        value = component.backgroundColor,
                        onValueChange = component::setBackgroundColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun CollageSettingsPanel(
    component: CollageMakerComponent,
) {
    val tabLabel = stringResource(CoreRes.string.settings)
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = TAB_SETTINGS, label = tabLabel)) },
        userScrollEnabled = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EnhancedSliderItem(
                modifier = Modifier.fillMaxWidth(),
                value = component.outputScaleRatio,
                title = stringResource(CoreRes.string.output_image_scale),
                valueRange = 0.5f..4f,
                internalStateTransformation = { it.roundToTwoDigits() },
                onValueChange = component::setOutputScaleRatio,
                sliderModifier = Modifier.padding(
                    top = 12.dp,
                    start = 12.dp,
                    end = 12.dp,
                    bottom = 8.dp,
                ),
                icon = CoreIcons.Outlined.LinePhotoSizeSmall,
                shape = ShapeDefaults.extraLarge,
            )
            PreferenceRowSwitch(
                title = stringResource(CoreRes.string.disable_rotation),
                subtitle = stringResource(CoreRes.string.disable_rotation_sub),
                checked = component.disableRotation,
                startIcon = CoreIcons.Outlined.LineSwipeVertical,
                onClick = component::setDisableRotation,
            )
            PreferenceRowSwitch(
                title = stringResource(CoreRes.string.enable_snapping_to_borders),
                subtitle = stringResource(CoreRes.string.enable_snapping_to_borders_sub),
                checked = component.enableSnapToBorders,
                startIcon = CoreIcons.Outlined.LinePinEnd,
                onClick = component::setEnableSnapToBorders,
            )
        }
    }
}

@Composable
private fun rememberHandleDrawable(): Drawable {
    val context = LocalContext.current
    val width = with(LocalDensity.current) { 42.dp.roundToPx() }
    val height = width / 2
    val backgroundColor = MaterialTheme.colorScheme.tertiaryContainer
    val iconColor = MaterialTheme.colorScheme.onTertiaryContainer

    return remember(width, backgroundColor, iconColor, context) {
        val container = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.Transparent.toArgb())
            setSize(width, width)
        }

        val box = GradientDrawable().apply {
            mutate()
            shape = GradientDrawable.RECTANGLE
            cornerRadius = height / 2f
            setColor(backgroundColor.toArgb())
            setSize(width, height)
        }
        val icon = AppCompatResources
            .getDrawable(context, CoreRes.drawable.outline_drag_handle_24)!!
            .mutate()

        DrawableCompat.setTint(icon, iconColor.toArgb())

        LayerDrawable(arrayOf(container, box, icon)).apply {
            val insetH = 0
            val insetV = (width - height) / 2
            val inset = (width * 0.2f).toInt()

            setLayerInset(0, 0, 0, 0, 0)
            setLayerInset(1, insetH, insetV, insetH, insetV)
            setLayerInset(2, inset, inset, inset, inset)
            setBounds(0, 0, width, height)
        }
    }
}
